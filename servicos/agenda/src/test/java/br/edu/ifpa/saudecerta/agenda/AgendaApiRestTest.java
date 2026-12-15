package br.edu.ifpa.saudecerta.agenda;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.anonymous;

import br.edu.ifpa.saudecerta.agenda.application.CadastroPort;
import br.edu.ifpa.saudecerta.shared.excecoes.CadastroIndisponivelException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.TestPropertySource;

@SpringBootTest
@AutoConfigureMockMvc
@Import(AgendaApiRestTest.ClockConfig.class)
@TestPropertySource(properties = "saudecerta.jwt.segredo=segredo-teste-saudecerta-com-mais-de-32")
@WithMockUser(roles = "RECEPCAO")
class AgendaApiRestTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 1, 5);

    @Test
    void semTokenRetorna401EPacienteErradoRetorna403() throws Exception {
        mockMvc.perform(get("/api/consultas/1").with(anonymous()))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));

        mockMvc.perform(post("/api/consultas")
                        .with(user("paciente").roles("PACIENTE"))
                        .contentType("application/json")
                        .content(corpo(1, 10, HOJE.atTime(8, 0))))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
    }

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockBean
    private CadastroPort cadastro;

    @BeforeEach
    void limparEPrepararCadastros() {
        jdbc.update("DELETE FROM age_consulta");
        when(cadastro.pacienteAtivo(1L, null)).thenReturn(true);
        when(cadastro.profissionalAtivo(10L, null)).thenReturn(true);
    }

    @Test
    void conflitoDeHorarioRetorna409EHorarioForaDaGradeRetorna422() throws Exception {
        mockMvc.perform(post("/api/consultas").contentType("application/json")
                        .content(corpo(1, 10, HOJE.atTime(8, 0))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/consultas").contentType("application/json")
                        .content(corpo(1, 10, HOJE.atTime(8, 0))))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.codigo").value("CONFLITO"));

        mockMvc.perform(post("/api/consultas").contentType("application/json")
                        .content(corpo(1, 10, HOJE.atTime(8, 15))))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void duasMarcacoesConcorrentesDoMesmoSlotResultamEmUmaCriacaoEUmConflito() throws Exception {
        CountDownLatch inicio = new CountDownLatch(1);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            Future<Integer> primeira = executor.submit(() -> postarConcorrentemente(inicio));
            Future<Integer> segunda = executor.submit(() -> postarConcorrentemente(inicio));
            inicio.countDown();
            int statusA = primeira.get();
            int statusB = segunda.get();
            assertTrue((statusA == 201 && statusB == 409) || (statusA == 409 && statusB == 201));
        } finally {
            executor.shutdownNow();
        }
    }

    @Test
    void cadastroIndisponivelRetorna503ComEnvelope() throws Exception {
        when(cadastro.pacienteAtivo(2L, null)).thenThrow(new CadastroIndisponivelException());

        mockMvc.perform(post("/api/consultas").contentType("application/json")
                        .content(corpo(2, 10, HOJE.atTime(8, 0))))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("SERVICO_INDISPONIVEL"))
                .andExpect(jsonPath("$.mensagem").value("Cadastro indisponível."))
                .andExpect(jsonPath("$.timestamp").exists());
    }

    @Test
    void cancelamentoLiberaHorarioMasNaoPodeCancelarConsultaNaoAgendada() throws Exception {
        Long consultaId = criar(HOJE.atTime(9, 0));
        mockMvc.perform(patch("/api/consultas/" + consultaId).contentType("application/json")
                        .content("{\"status\":\"CANCELADA\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"));

        criar(HOJE.atTime(9, 0));
        mockMvc.perform(patch("/api/consultas/" + consultaId).contentType("application/json")
                        .content("{\"status\":\"CANCELADA\"}"))
                .andExpect(status().isUnprocessableEntity());

        Long realizadaId = criar(HOJE.atTime(10, 0));
        mockMvc.perform(post("/api/consultas/" + realizadaId + "/realizacao")
                        .with(user("teste").roles("PROFISSIONAL")))
                .andExpect(status().isOk());
        mockMvc.perform(patch("/api/consultas/" + realizadaId).contentType("application/json")
                        .content("{\"status\":\"CANCELADA\"}"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void realizacaoEIdempotenteMasRecusaConsultaFuturaCanceladaOuInexistente() throws Exception {
        Long consultaId = criar(HOJE.atTime(8, 0));

        mockMvc.perform(post("/api/consultas/" + consultaId + "/realizacao")
                        .with(user("teste").roles("PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REALIZADA"));
        mockMvc.perform(post("/api/consultas/" + consultaId + "/realizacao")
                        .with(user("teste").roles("PROFISSIONAL")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REALIZADA"));

        Long futuraId = criar(HOJE.plusDays(1).atTime(8, 0));
        mockMvc.perform(post("/api/consultas/" + futuraId + "/realizacao")
                        .with(user("teste").roles("PROFISSIONAL")))
                .andExpect(status().isUnprocessableEntity());

        Long canceladaId = criar(HOJE.atTime(9, 0));
        mockMvc.perform(patch("/api/consultas/" + canceladaId).contentType("application/json")
                        .content("{\"status\":\"CANCELADA\"}"))
                .andExpect(status().isOk());
        mockMvc.perform(post("/api/consultas/" + canceladaId + "/realizacao")
                        .with(user("teste").roles("PROFISSIONAL")))
                .andExpect(status().isUnprocessableEntity());

        mockMvc.perform(post("/api/consultas/999999/realizacao")
                        .with(user("teste").roles("PROFISSIONAL")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    void consultaPorIdERotaDeHealthEstaoDisponiveis() throws Exception {
        Long consultaId = criar(HOJE.atTime(10, 30));

        mockMvc.perform(get("/api/consultas/" + consultaId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(consultaId));
        mockMvc.perform(get("/api/consultas/999999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.timestamp").exists());
        mockMvc.perform(get("/actuator/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"));
    }

    @Test
    void consultaDoDiaEAgendaDoProfissionalMantemAsRotasPublicas() throws Exception {
        criar(HOJE.atTime(8, 0));

        mockMvc.perform(get("/api/consultas")
                        .param("data", HOJE.toString())
                        .param("profissionalId", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].profissionalId").value(10));
        mockMvc.perform(get("/api/profissionais/10/agenda").param("data", HOJE.toString()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0]").value("2026-01-05T08:30:00"));
    }

    private Long criar(LocalDateTime dataHora) throws Exception {
        MvcResult resultado = mockMvc.perform(post("/api/consultas").contentType("application/json")
                        .content(corpo(1, 10, dataHora)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(resultado.getResponse().getContentAsString()).get("id").asLong();
    }

    private int postarConcorrentemente(CountDownLatch inicio) throws Exception {
        inicio.await();
        return mockMvc.perform(post("/api/consultas").contentType("application/json")
                        .with(user("teste").roles("RECEPCAO"))
                        .content(corpo(1, 10, HOJE.atTime(11, 0))))
                .andReturn().getResponse().getStatus();
    }

    private static String corpo(long pacienteId, long profissionalId, LocalDateTime dataHora) {
        return "{\"pacienteId\":" + pacienteId + ",\"profissionalId\":" + profissionalId
                + ",\"dataHora\":\"" + dataHora + "\"}";
    }

    @TestConfiguration
    static class ClockConfig {

        @Bean
        @Primary
        Clock fixedClock() {
            return Clock.fixed(Instant.parse("2026-01-05T12:00:00Z"), ZoneId.of("America/Belem"));
        }
    }
}

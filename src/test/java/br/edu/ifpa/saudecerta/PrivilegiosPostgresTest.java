package br.edu.ifpa.saudecerta;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifpa.saudecerta.prontuario.application.AlterarStatusExameService;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultaPort;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultaResumo;
import java.time.LocalDateTime;
import java.util.Optional;
import org.springframework.boot.test.mock.mockito.MockBean;
import static org.mockito.Mockito.when;
import br.edu.ifpa.saudecerta.prontuario.domain.SolicitacaoDeExame;
import br.edu.ifpa.saudecerta.prontuario.domain.SolicitacaoDeExameRepository;
import br.edu.ifpa.saudecerta.prontuario.domain.StatusExame;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import com.jayway.jsonpath.JsonPath;
import java.sql.SQLException;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import br.edu.ifpa.saudecerta.seguranca.ComoUsuario;
import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * ADR-006, teste obrigatório do E3: a aplicação roda contra PostgreSQL conectada como o
 * usuário restrito saudecerta_app (o Flyway usa o dono das tabelas), e o banco recusa o que
 * os privilégios não permitem. Sem Docker na máquina, o teste é pulado.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Testcontainers(disabledWithoutDocker = true)
class PrivilegiosPostgresTest {

    private static final String SEM_PERMISSAO = "42501";

    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withInitScript("postgres/usuario-aplicacao.sql");

    @DynamicPropertySource
    static void banco(DynamicPropertyRegistry registro) {
        registro.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registro.add("spring.datasource.username", () -> "saudecerta_app");
        registro.add("spring.datasource.password", () -> "saudecerta_app");
        registro.add("spring.flyway.user", POSTGRES::getUsername);
        registro.add("spring.flyway.password", POSTGRES::getPassword);
    }

    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired SolicitacaoDeExameRepository exames;
    @Autowired AlterarStatusExameService alterarStatus;
    @MockBean ConsultaPort consultas;

    private static Long atendimentoId;
    private static Long profissionalDoAtendimento;

    @Test
    void conectaComoUsuarioDaAplicacao() {
        assertThat(jdbc.queryForObject("SELECT current_user", String.class)).isEqualTo("saudecerta_app");
    }

    @Test
    void atendimentoAceitaInsercaoMasRecusaUpdateEDelete() throws Exception {
        long id = atendimento();
        assertSemPermissao("UPDATE pro_atendimento SET conduta = 'alterada' WHERE id = " + id);
        assertSemPermissao("DELETE FROM pro_atendimento WHERE id = " + id);
        assertSemPermissao("UPDATE pro_complemento SET texto = 'alterado'");
        assertSemPermissao("DELETE FROM pro_prontuario");
    }

    @Test
    void auditoriaECadastroNaoPodemSerApagados() throws Exception {
        atendimento();
        assertThat(jdbc.queryForObject("SELECT count(*) FROM aud_registro_auditoria", Long.class)).isPositive();
        assertSemPermissao("UPDATE aud_registro_auditoria SET acao = 'X'");
        assertSemPermissao("DELETE FROM aud_registro_auditoria");
        assertSemPermissao("DELETE FROM cad_paciente");
        assertSemPermissao("DELETE FROM age_consulta");
    }

    @Test
    void exameSoMudaAColunaStatus() throws Exception {
        long atendimento = atendimento();
        long exame = exames.inserir(new SolicitacaoDeExame(null, atendimento)).getId();
        long auditoriaAntes = jdbc.queryForObject("SELECT count(*) FROM aud_registro_auditoria", Long.class);

        alterarStatus.alterar(exame, 7L, StatusExame.REALIZADO);

        Map<String, Object> linha = jdbc.queryForMap(
                "SELECT atendimento_id, status FROM pro_solicitacao_exame WHERE id = ?", exame);
        assertThat(linha).containsEntry("status", "REALIZADO").containsEntry("atendimento_id", atendimento);
        assertThat(jdbc.queryForObject("SELECT count(*) FROM aud_registro_auditoria", Long.class))
                .isEqualTo(auditoriaAntes + 1);

        assertSemPermissao("UPDATE pro_solicitacao_exame SET atendimento_id = atendimento_id WHERE id = " + exame);
        assertSemPermissao("DELETE FROM pro_solicitacao_exame WHERE id = " + exame);

        assertThatThrownBy(() -> alterarStatus.alterar(exame, 7L, StatusExame.CANCELADO))
                .isInstanceOf(RegraDeNegocioException.class);
        assertThat(jdbc.queryForObject("SELECT status FROM pro_solicitacao_exame WHERE id = ?", String.class, exame))
                .isEqualTo("REALIZADO");
    }

    /** A trava do último administrador (SELECT FOR UPDATE) precisa funcionar só com UPDATE na coluna ativo. */
    @Test
    void ultimoAdministradorERecusadoComOUsuarioRestrito() throws Exception {
        long admin = jdbc.queryForObject("SELECT id FROM seg_usuario WHERE login = 'admin'", Long.class);
        mvc.perform(patch("/api/usuarios/" + admin + "/status").with(ComoUsuario.admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":false}"))
                .andExpect(status().isUnprocessableEntity());
        assertSemPermissao("UPDATE seg_usuario SET perfil = 'ADMIN'");
    }

    private void assertSemPermissao(String sql) {
        assertThatThrownBy(() -> jdbc.update(sql))
                .hasRootCauseInstanceOf(SQLException.class)
                .satisfies(e -> assertThat(((SQLException) e.getCause()).getSQLState()).isEqualTo(SEM_PERMISSAO));
    }

    /** Fluxo real pela API, com o usuário restrito: especialidade, paciente, profissional, consulta e atendimento. */
    private long atendimento() throws Exception {
        if (atendimentoId != null) {
            return atendimentoId;
        }
        long especialidade = criar("/api/especialidades", "{\"nome\":\"Clinica Geral\"}");
        long paciente = criar("/api/pacientes",
                "{\"nome\":\"Ana Souza\",\"cpf\":\"52998224725\",\"dataNascimento\":\"1990-05-10\"}");
        long profissional = criar("/api/profissionais",
                "{\"nome\":\"Dr. Paulo\",\"especialidadeIds\":[" + especialidade + "]}");
        // Segunda-feira no passado: dentro da grade e já ocorrida (RN03).
        profissionalDoAtendimento = profissional;
        long consulta = criar("/api/consultas", "{\"pacienteId\":" + paciente + ",\"profissionalId\":"
                + profissional + ",\"dataHora\":\"2026-11-30T08:00:00\"}");
        when(consultas.buscarConsulta(consulta)).thenReturn(Optional.of(new ConsultaResumo(
                consulta, paciente, profissional, LocalDateTime.of(2026, 11, 30, 8, 0), "AGENDADA")));
        atendimentoId = criar("/api/consultas/" + consulta + "/atendimento",
                "{\"queixa\":\"dor de cabeca\",\"evolucao\":\"estavel\",\"conduta\":\"repouso\"}");
        return atendimentoId;
    }

    private long criar(String uri, String json) throws Exception {
        var identidade = uri.endsWith("/atendimento")
                ? ComoUsuario.como(Perfil.PROFISSIONAL, profissionalDoAtendimento)
                : ComoUsuario.admin();
        String resposta = mvc.perform(post(uri).with(identidade)
                        .contentType(MediaType.APPLICATION_JSON).content(json))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }
}

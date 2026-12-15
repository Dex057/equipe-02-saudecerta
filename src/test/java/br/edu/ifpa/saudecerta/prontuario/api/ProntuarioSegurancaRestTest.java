package br.edu.ifpa.saudecerta.prontuario.api;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultaPort;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultaResumo;
import br.edu.ifpa.saudecerta.prontuario.domain.Atendimento;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.prontuario.domain.ProntuarioRepository;
import br.edu.ifpa.saudecerta.seguranca.ComoUsuario;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/** RN06/RNF01: filtro JWT, autorizacao de caso de uso e trilha de acesso negado. */
@SpringBootTest
@AutoConfigureMockMvc
class ProntuarioSegurancaRestTest {
    @Autowired MockMvc mvc;
    @Autowired JdbcTemplate jdbc;
    @Autowired AtendimentoRepository atendimentos;
    @Autowired ProntuarioRepository prontuarios;
    @MockBean ConsultaPort consultas;

    @Test
    void semTokenNoProntuarioDa401() throws Exception {
        mvc.perform(get("/api/pacientes/733001/prontuario"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
    }

    @Test
    @Transactional
    void recepcaoEAdminRecebem403ComAuditoriaDeAcessoNegado() throws Exception {
        for (Perfil perfil : new Perfil[] { Perfil.RECEPCAO, Perfil.ADMIN }) {
            mvc.perform(get("/api/pacientes/733001/prontuario")
                            .with(ComoUsuario.como(perfil, null)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        }
        Long registrados = jdbc.queryForObject(
                "select count(*) from aud_registro_auditoria where tipo = 'ACESSO_NEGADO' " +
                "and usuario_id = ? and detalhe like ?", Long.class,
                ComoUsuario.USUARIO_ID, "%/api/pacientes/733001/prontuario%");
        assertThat(registrados).isGreaterThanOrEqualTo(2L);
    }

    @Test
    void pacienteSoAcessaSeuHistoricoEProfissionalAcessaQualquerPaciente() throws Exception {
        mvc.perform(get("/api/pacientes/733002/prontuario")
                        .with(ComoUsuario.como(Perfil.PACIENTE, 733002L)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pacienteId").value(733002));
        mvc.perform(get("/api/pacientes/733003/prontuario")
                        .with(ComoUsuario.como(Perfil.PACIENTE, 733002L)))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/pacientes/733003/prontuario")
                        .with(ComoUsuario.como(Perfil.PROFISSIONAL, 17L)))
                .andExpect(status().isOk());
    }

    @Test
    @Transactional
    void profissionalRegistraEEventoGuardaIdDoUsuarioDoJwt() throws Exception {
        Long consulta = 778801L;
        Long paciente = 778802L;
        when(consultas.buscarConsulta(consulta)).thenReturn(Optional.of(new ConsultaResumo(
                consulta, paciente, 17L, LocalDateTime.of(2026, 12, 1, 9, 0), "AGENDADA")));
        mvc.perform(post("/api/consultas/" + consulta + "/atendimento")
                        .with(ComoUsuario.como(Perfil.PROFISSIONAL, 17L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"queixa\":\"Dor\",\"evolucao\":\"Estavel\",\"conduta\":\"Repouso\"}"))
                .andExpect(status().isCreated());
        verify(consultas).marcarRealizada(consulta);
        Long registros = jdbc.queryForObject(
                "select count(*) from aud_registro_auditoria where tipo = 'ESCRITA' " +
                "and usuario_id = ? and paciente_id = ?", Long.class, ComoUsuario.USUARIO_ID, paciente);
        assertThat(registros).isGreaterThanOrEqualTo(1L);
    }

    @Test
    @Transactional
    void profissionalNaoRegistraAtendimentoNaConsultaDeOutro() throws Exception {
        Long consulta = 778831L;
        when(consultas.buscarConsulta(consulta)).thenReturn(Optional.of(new ConsultaResumo(
                consulta, 778832L, 17L, LocalDateTime.of(2026, 12, 1, 9, 0), "AGENDADA")));

        mvc.perform(post("/api/consultas/" + consulta + "/atendimento")
                        .with(ComoUsuario.como(Perfil.PROFISSIONAL, 18L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"queixa\":\"Dor\",\"evolucao\":\"Estavel\",\"conduta\":\"Repouso\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));

        assertThat(atendimentos.existePorConsultaId(consulta)).isFalse();
        verify(consultas, never()).marcarRealizada(anyLong());

    }

    @Test
    void recepcaoNaoRegistraEAdminNaoAlteraExame() throws Exception {
        mvc.perform(post("/api/consultas/778899/atendimento")
                        .with(ComoUsuario.como(Perfil.RECEPCAO, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"queixa\":\"Dor\",\"evolucao\":\"Estavel\",\"conduta\":\"Repouso\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/exames/778899/status")
                        .with(ComoUsuario.como(Perfil.ADMIN, null))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REALIZADO\"}"))
                .andExpect(status().isForbidden());
    }

    @Test
    @Transactional
    void complementoSoPodeSerFeitoPeloProfissionalDaConsulta() throws Exception {
        Long idProntuario = prontuarios.buscarOuCriarPorPaciente(778820L);
        Atendimento atendimento = atendimentos.inserir(new Atendimento(
                null, idProntuario, 778821L, "Dor", "Estavel", "Repouso", Instant.now()));
        when(consultas.buscarConsulta(778821L)).thenReturn(Optional.of(new ConsultaResumo(
                778821L, 778820L, 17L, LocalDateTime.of(2026, 12, 1, 9, 0), "REALIZADA")));
        String uri = "/api/atendimentos/" + atendimento.getId() + "/complementos";
        mvc.perform(post(uri).with(ComoUsuario.como(Perfil.PROFISSIONAL, 18L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"Retorno\"}"))
                .andExpect(status().isForbidden());
        mvc.perform(post(uri).with(ComoUsuario.como(Perfil.PROFISSIONAL, 17L))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"texto\":\"Retorno\"}"))
                .andExpect(status().isCreated());
    }
}

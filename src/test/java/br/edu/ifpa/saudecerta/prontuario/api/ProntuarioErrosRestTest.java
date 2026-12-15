package br.edu.ifpa.saudecerta.prontuario.api;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import static br.edu.ifpa.saudecerta.seguranca.ComoUsuario.como;
import br.edu.ifpa.saudecerta.prontuario.application.AutorizacaoProntuario;
import br.edu.ifpa.saudecerta.prontuario.application.AgendaIndisponivelException;
import br.edu.ifpa.saudecerta.prontuario.application.RegistrarAtendimentoFacade;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
class ProntuarioErrosRestTest {
    @Autowired MockMvc mvc;
    @MockBean AutorizacaoProntuario autorizacao;
    @MockBean RegistrarAtendimentoFacade facade;

    @Test
    void agendaIndisponivelDevolve503ComEnvelope() throws Exception {
        when(autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(12L)).thenReturn(7L);
        when(facade.registrar(12L, 7L, "Dor", "Estável", "Repouso"))
                .thenThrow(new AgendaIndisponivelException("Agenda indisponível."));
        mvc.perform(post("/api/consultas/12/atendimento").with(como(Perfil.PROFISSIONAL, 17L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"queixa\":\"Dor\",\"evolucao\":\"Estável\",\"conduta\":\"Repouso\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.codigo").value("AGENDA_INDISPONIVEL"));
    }

    @Test
    void exameInexistenteDevolve404() throws Exception {
        when(autorizacao.exigirUsuarioAutorizadoParaAlterarExame(999L)).thenReturn(7L);
        mvc.perform(patch("/api/exames/999/status").with(como(Perfil.PROFISSIONAL, 17L))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"status\":\"REALIZADO\"}"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.codigo").value("NAO_ENCONTRADO"));
    }

    @Test
    void pacienteIdInvalidoDevolve400() throws Exception {
        mvc.perform(get("/api/pacientes/0/prontuario").with(como(Perfil.PROFISSIONAL, 17L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"));
    }

    @Test
    void paginaNegativaDevolve400() throws Exception {
        mvc.perform(get("/api/pacientes/10/prontuario?page=-1").with(como(Perfil.PROFISSIONAL, 17L)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.codigo").value("VALIDACAO"));
    }
}

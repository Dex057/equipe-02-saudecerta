package br.edu.ifpa.saudecerta.prontuario.infra;

import br.edu.ifpa.saudecerta.prontuario.application.AgendaIndisponivelException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.io.IOException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.client.ClientHttpRequestFactory;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

class AgendaRestAdapterTest {
    private MockRestServiceServer servidor;
    private AgendaRestAdapter adapter;

    @BeforeEach
    void preparar() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://localhost:8081");
        servidor = MockRestServiceServer.bindTo(builder).build();
        adapter = new AgendaRestAdapter(builder.build());
    }

    @AfterEach
    void limpar() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void buscaConsultaERepassaAuthorization() {
        var req = new MockHttpServletRequest();
        req.addHeader("Authorization", "Bearer token-de-teste");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
        servidor.expect(requestTo("http://localhost:8081/api/consultas/22"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header("Authorization", "Bearer token-de-teste"))
                .andRespond(withSuccess("{\"id\":22,\"pacienteId\":5,\"profissionalId\":17,"
                        + "\"dataHora\":\"2026-12-01T09:00:00\",\"status\":\"AGENDADA\"}",
                        MediaType.APPLICATION_JSON));
        var consulta = adapter.buscarConsulta(22L).orElseThrow();
        assertEquals(Long.valueOf(5L), consulta.pacienteId());
        assertEquals(Long.valueOf(17L), consulta.profissionalId());
        servidor.verify();
    }

    @Test
    void consultaInexistenteRetornaOptionalVazio() {
        servidor.expect(requestTo("http://localhost:8081/api/consultas/999"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.NOT_FOUND));
        assertTrue(adapter.buscarConsulta(999L).isEmpty());
        servidor.verify();
    }

    @Test
    void realizacao200Concluida() {
        servidor.expect(requestTo("http://localhost:8081/api/consultas/22/realizacao"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withSuccess("{\"id\":22,\"status\":\"REALIZADA\"}",
                        MediaType.APPLICATION_JSON));
        assertDoesNotThrow(() -> adapter.marcarRealizada(22L));
        servidor.verify();
    }

    @Test
    void realizacao422ViraRegraDeNegocio() {
        servidor.expect(requestTo("http://localhost:8081/api/consultas/22/realizacao"))
                .andRespond(withStatus(org.springframework.http.HttpStatus.UNPROCESSABLE_ENTITY));
        assertThrows(RegraDeNegocioException.class, () -> adapter.marcarRealizada(22L));
        servidor.verify();
    }

    @Test
    void negativa403DaAgendaViraAccessDeniedException() {
        servidor.expect(requestTo("http://localhost:8081/api/consultas/22"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withStatus(org.springframework.http.HttpStatus.FORBIDDEN));
        servidor.expect(requestTo("http://localhost:8081/api/consultas/22/realizacao"))
                .andExpect(method(HttpMethod.POST))
                .andRespond(withStatus(org.springframework.http.HttpStatus.FORBIDDEN));

        assertThrows(AccessDeniedException.class, () -> adapter.buscarConsulta(22L));
        assertThrows(AccessDeniedException.class, () -> adapter.marcarRealizada(22L));
        servidor.verify();
    }

    @Test
    void falha500DaAgendaVira503() {
        servidor.expect(requestTo("http://localhost:8081/api/consultas/22"))
                .andRespond(withServerError());
        assertThrows(AgendaIndisponivelException.class, () -> adapter.buscarConsulta(22L));
        servidor.verify();
    }

    @Test
    void erroDeConexaoVira503() {
        ClientHttpRequestFactory falha = (uri, method) -> {
            throw new IOException("Simulação de indisponibilidade");
        };
        AgendaRestAdapter indisponivel = new AgendaRestAdapter(
                RestClient.builder().baseUrl("http://localhost:8081").requestFactory(falha).build());
        assertThrows(AgendaIndisponivelException.class, () -> indisponivel.buscarConsulta(22L));
    }
}

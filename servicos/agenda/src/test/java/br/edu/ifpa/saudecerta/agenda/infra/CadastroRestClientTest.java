package br.edu.ifpa.saudecerta.agenda.infra;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import br.edu.ifpa.saudecerta.shared.excecoes.CadastroIndisponivelException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

class CadastroRestClientTest {

    private MockRestServiceServer server;
    private CadastroRestClient cadastro;

    @BeforeEach
    void prepararCliente() {
        RestClient.Builder builder = RestClient.builder().baseUrl("http://cadastro.test");
        server = MockRestServiceServer.bindTo(builder).build();
        cadastro = new CadastroRestClient(builder.build());
    }

    @Test
    void buscaPacientePorHttpIgnorandoCamposExtrasERepassaAuthorization() {
        server.expect(requestTo("http://cadastro.test/api/pacientes/7"))
                .andExpect(method(HttpMethod.GET))
                .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-de-teste"))
                .andRespond(withSuccess(
                        "{\"id\":7,\"nome\":\"Ana\",\"ativo\":true,\"campoAdicional\":\"ignorado\"}",
                        MediaType.APPLICATION_JSON));

        assertTrue(cadastro.pacienteAtivo(7L, "Bearer token-de-teste"));
        server.verify();
    }

    @Test
    void buscaProfissionalPeloContratoDoCadastroEDevolveInativo() {
        server.expect(requestTo("http://cadastro.test/api/profissionais/12"))
                .andExpect(method(HttpMethod.GET))
                .andRespond(withSuccess(
                        "{\"id\":12,\"nome\":\"Paulo\",\"ativo\":false,"
                                + "\"especialidades\":[{\"id\":1,\"nome\":\"Clínica\"}]}",
                        MediaType.APPLICATION_JSON));

        assertFalse(cadastro.profissionalAtivo(12L, null));
        server.verify();
    }

    @Test
    void cadastro404SignificaRegistroAusenteMasErroDeServidorViraServicoIndisponivel() {
        server.expect(requestTo("http://cadastro.test/api/pacientes/999"))
                .andRespond(withStatus(HttpStatus.NOT_FOUND));
        server.expect(requestTo("http://cadastro.test/api/pacientes/1"))
                .andRespond(withServerError());

        assertFalse(cadastro.pacienteAtivo(999L, null));
        assertThrows(CadastroIndisponivelException.class, () -> cadastro.pacienteAtivo(1L, null));
        server.verify();
    }

    @Test
    void cadastro401Ou403NaoViraIndisponibilidade() {
        server.expect(requestTo("http://cadastro.test/api/profissionais/10"))
                .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
        server.expect(requestTo("http://cadastro.test/api/profissionais/11"))
                .andRespond(withStatus(HttpStatus.FORBIDDEN));

        assertFalse(cadastro.profissionalAtivo(10L, "Bearer paciente"));
        assertFalse(cadastro.profissionalAtivo(11L, "Bearer paciente"));
        server.verify();
    }
}

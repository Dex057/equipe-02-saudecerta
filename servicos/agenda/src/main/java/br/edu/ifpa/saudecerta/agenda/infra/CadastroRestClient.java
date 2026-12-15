package br.edu.ifpa.saudecerta.agenda.infra;

import br.edu.ifpa.saudecerta.agenda.application.CadastroPort;
import br.edu.ifpa.saudecerta.shared.excecoes.CadastroIndisponivelException;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

public class CadastroRestClient implements CadastroPort {

    private final RestClient client;

    public CadastroRestClient(RestClient client) {
        this.client = client;
    }

    @Override
    public boolean pacienteAtivo(Long id, String authorization) {
        return buscarAtivo("/api/pacientes/{id}", id, authorization);
    }

    @Override
    public boolean profissionalAtivo(Long id, String authorization) {
        return buscarAtivo("/api/profissionais/{id}", id, authorization);
    }

    private boolean buscarAtivo(String path, Long id, String authorization) {
        try {
            CadastroResposta resposta = client.get()
                    .uri(path, id)
                    .headers(headers -> adicionarAutorizacao(headers, authorization))
                    .retrieve()
                    .body(CadastroResposta.class);
            if (resposta == null) {
                throw new CadastroIndisponivelException();
            }
            return resposta.ativo();
        } catch (HttpClientErrorException.NotFound exception) {
            return false;
        } catch (HttpClientErrorException.Unauthorized | HttpClientErrorException.Forbidden exception) {
            return false;
        } catch (RestClientException exception) {
            throw new CadastroIndisponivelException(exception);
        }
    }

    private static void adicionarAutorizacao(HttpHeaders headers, String authorization) {
        if (authorization != null && !authorization.isBlank()) {
            headers.set(HttpHeaders.AUTHORIZATION, authorization);
        }
    }
}

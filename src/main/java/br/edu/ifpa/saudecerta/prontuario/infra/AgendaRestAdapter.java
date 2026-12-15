package br.edu.ifpa.saudecerta.prontuario.infra;

import br.edu.ifpa.saudecerta.prontuario.application.AgendaIndisponivelException;
import br.edu.ifpa.saudecerta.prontuario.application.AgendaRespostaException;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultaPort;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultaResumo;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.http.HttpHeaders;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/** Traduz o contrato HTTP da issue #41 para a porta consumida pelo Prontuário. */
@Component
public class AgendaRestAdapter implements ConsultaPort {

    private final RestClient http;

    public AgendaRestAdapter(@Qualifier("agendaRestClient") RestClient http) {
        this.http = http;
    }

    @Override
    public Optional<ConsultaResumo> buscarConsulta(Long consultaId) {
        try {
            ConsultaResumo consulta = http.get()
                    .uri("/api/consultas/{id}", consultaId)
                    .headers(this::repassarAutorizacao)
                    .retrieve()
                    .body(ConsultaResumo.class);
            if (consulta == null) {
                throw new AgendaIndisponivelException("Agenda retornou resposta vazia.");
            }
            return Optional.of(consulta);
        } catch (RestClientResponseException e) {
            if (e.getStatusCode().value() == 404) {
                return Optional.empty();
            }
            throw traduzirErroHttp(e);
        } catch (RestClientException e) {
            throw new AgendaIndisponivelException("Agenda indisponível.", e);
        }
    }

    @Override
    public void marcarRealizada(Long consultaId) {
        try {
            http.post()
                    .uri("/api/consultas/{id}/realizacao", consultaId)
                    .headers(this::repassarAutorizacao)
                    .retrieve()
                    .toBodilessEntity();
        } catch (RestClientResponseException e) {
            throw traduzirErroHttp(e);
        } catch (RestClientException e) {
            throw new AgendaIndisponivelException("Agenda indisponível.", e);
        }
    }

    private RuntimeException traduzirErroHttp(RestClientResponseException e) {
        int status = e.getStatusCode().value();
        if (status == 404) {
            return new RecursoNaoEncontradoException("Consulta não encontrada.");
        }
        if (status == 422) {
            return new RegraDeNegocioException("A consulta não pode ser realizada.");
        }
        if (status == 403) {
            return new AccessDeniedException("A Agenda negou o acesso à consulta.");
        }
        if (status >= 400 && status < 500) {
            return new AgendaRespostaException(status);
        }
        return new AgendaIndisponivelException("Agenda indisponível.", e);
    }

    private void repassarAutorizacao(HttpHeaders headers) {
        if (RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs) {
            String authorization = attrs.getRequest().getHeader(HttpHeaders.AUTHORIZATION);
            if (authorization != null && !authorization.isBlank()) {
                headers.set(HttpHeaders.AUTHORIZATION, authorization);
            }
        }
    }
}

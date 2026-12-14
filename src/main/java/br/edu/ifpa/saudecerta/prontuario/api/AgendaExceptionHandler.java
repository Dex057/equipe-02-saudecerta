package br.edu.ifpa.saudecerta.prontuario.api;

import br.edu.ifpa.saudecerta.prontuario.application.AgendaIndisponivelException;
import br.edu.ifpa.saudecerta.prontuario.application.AgendaRespostaException;
import br.edu.ifpa.saudecerta.shared.excecoes.RespostaErro;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** Tratador localizado no Prontuário; não precisa alterar shared/GlobalExceptionHandler. */
@Order(Ordered.HIGHEST_PRECEDENCE)
@RestControllerAdvice
public class AgendaExceptionHandler {

    @ExceptionHandler(AgendaIndisponivelException.class)
    public ResponseEntity<RespostaErro> indisponivel(AgendaIndisponivelException e) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
                .body(RespostaErro.de("AGENDA_INDISPONIVEL", "Agenda indisponível. Tente novamente."));
    }

    @ExceptionHandler(AgendaRespostaException.class)
    public ResponseEntity<RespostaErro> respostaRemota(AgendaRespostaException e) {
        String codigo = switch (e.status()) {
            case 401 -> "NAO_AUTENTICADO";
            case 403 -> "ACESSO_NEGADO";
            default -> "REQUISICAO_INVALIDA";
        };
        return ResponseEntity.status(e.status())
                .body(RespostaErro.de(codigo, e.getMessage()));
    }
}

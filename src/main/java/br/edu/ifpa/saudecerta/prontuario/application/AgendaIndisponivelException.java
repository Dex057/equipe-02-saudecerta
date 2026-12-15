package br.edu.ifpa.saudecerta.prontuario.application;

/** Falha de comunicação com a Agenda, mapeada para HTTP 503. */
public class AgendaIndisponivelException extends RuntimeException {
    public AgendaIndisponivelException(String mensagem) {
        super(mensagem);
    }

    public AgendaIndisponivelException(String mensagem, Throwable causa) {
        super(mensagem, causa);
    }
}

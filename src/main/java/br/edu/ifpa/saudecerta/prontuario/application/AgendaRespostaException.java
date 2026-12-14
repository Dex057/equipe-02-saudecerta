package br.edu.ifpa.saudecerta.prontuario.application;

/** Resposta HTTP 4xx remota diferente de 404/422, sem propagar dados internos. */
public class AgendaRespostaException extends RuntimeException {
    private final int status;

    public AgendaRespostaException(int status) {
        super("A Agenda recusou a requisição.");
        this.status = status;
    }

    public int status() {
        return status;
    }
}

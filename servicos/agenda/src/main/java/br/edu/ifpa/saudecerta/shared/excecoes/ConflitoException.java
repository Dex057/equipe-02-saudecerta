package br.edu.ifpa.saudecerta.shared.excecoes;

public class ConflitoException extends RuntimeException {

    public ConflitoException(String mensagem) {
        super(mensagem);
    }
}

package br.edu.ifpa.saudecerta.shared.excecoes;

public class CadastroIndisponivelException extends RuntimeException {

    public CadastroIndisponivelException() {
        super("Cadastro indisponível.");
    }

    public CadastroIndisponivelException(Throwable causa) {
        super("Cadastro indisponível.", causa);
    }
}

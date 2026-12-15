package br.edu.ifpa.saudecerta.seguranca.application;

/** Login recusado (401). A mensagem é a mesma para login inexistente, senha errada e usuário inativo. */
public class CredenciaisInvalidasException extends RuntimeException {

    public CredenciaisInvalidasException() {
        super("Login ou senha inválidos.");
    }
}

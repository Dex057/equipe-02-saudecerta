package br.edu.ifpa.saudecerta.shared.excecoes;

import java.time.Instant;

public record RespostaErro(String codigo, String mensagem, Instant timestamp) {

    public static RespostaErro de(String codigo, String mensagem) {
        return new RespostaErro(codigo, mensagem, Instant.now());
    }
}

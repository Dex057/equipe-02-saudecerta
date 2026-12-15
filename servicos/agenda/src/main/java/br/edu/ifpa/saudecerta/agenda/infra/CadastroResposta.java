package br.edu.ifpa.saudecerta.agenda.infra;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CadastroResposta(Long id, String nome, boolean ativo) {
}

package br.edu.ifpa.saudecerta.agenda.application;

public interface CadastroPort {

    boolean pacienteAtivo(Long id, String authorization);

    boolean profissionalAtivo(Long id, String authorization);
}

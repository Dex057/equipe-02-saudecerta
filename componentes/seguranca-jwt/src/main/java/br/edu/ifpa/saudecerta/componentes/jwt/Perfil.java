package br.edu.ifpa.saudecerta.componentes.jwt;

/** Os quatro perfis do RF11 (ADR-004). No Spring, cada um vira a autoridade {@code ROLE_<PERFIL>}. */
public enum Perfil {
    RECEPCAO,
    PROFISSIONAL,
    ADMIN,
    PACIENTE;

    public String autoridade() {
        return "ROLE_" + name();
    }
}

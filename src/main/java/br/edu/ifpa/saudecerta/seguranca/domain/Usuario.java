package br.edu.ifpa.saudecerta.seguranca.domain;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;

/**
 * Quem entra no sistema (RF11, RF15). Guarda só o hash da senha (RNF07).
 * Profissional e paciente têm vínculo com o cadastro; recepção e admin não (ADR-004).
 */
public final class Usuario {

    private final Long id;
    private final String login;
    private final String senhaHash;
    private final Perfil perfil;
    private final Long vinculoId;
    private boolean ativo;

    private Usuario(Long id, String login, String senhaHash, Perfil perfil, Long vinculoId, boolean ativo) {
        this.id = id;
        this.login = login;
        this.senhaHash = senhaHash;
        this.perfil = perfil;
        this.vinculoId = vinculoId;
        this.ativo = ativo;
    }

    public static Usuario novo(String login, String senhaHash, Perfil perfil, Long vinculoId) {
        if (login == null || login.isBlank()) {
            throw new RegraDeNegocioException("Login é obrigatório.");
        }
        if (perfil == null) {
            throw new RegraDeNegocioException("Perfil é obrigatório.");
        }
        if (exigeVinculo(perfil) && vinculoId == null) {
            throw new RegraDeNegocioException("Perfil " + perfil + " exige vinculoId.");
        }
        if (!exigeVinculo(perfil) && vinculoId != null) {
            throw new RegraDeNegocioException("Perfil " + perfil + " não tem vínculo.");
        }
        return new Usuario(null, login.trim(), senhaHash, perfil, vinculoId, true);
    }

    public static Usuario reconstituir(Long id, String login, String senhaHash, Perfil perfil, Long vinculoId,
                                       boolean ativo) {
        return new Usuario(id, login, senhaHash, perfil, vinculoId, ativo);
    }

    public static boolean exigeVinculo(Perfil perfil) {
        return perfil == Perfil.PROFISSIONAL || perfil == Perfil.PACIENTE;
    }

    public void definirAtivo(boolean ativo) {
        this.ativo = ativo;
    }

    public Long id() { return id; }
    public String login() { return login; }
    public String senhaHash() { return senhaHash; }
    public Perfil perfil() { return perfil; }
    public Long vinculoId() { return vinculoId; }
    public boolean ativo() { return ativo; }
}

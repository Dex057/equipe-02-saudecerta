package br.edu.ifpa.saudecerta.seguranca.domain;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import java.util.List;
import java.util.Optional;

public interface UsuarioRepository {

    /** Grava um usuário novo. Login repetido lança ConflitoException. */
    Usuario criar(Usuario usuario);

    /** Só a coluna ativo muda (RF15; no PostgreSQL é o único UPDATE permitido, ADR-006). */
    void definirAtivo(Long id, boolean ativo);

    Optional<Usuario> buscarPorId(Long id);

    Optional<Usuario> buscarPorLogin(String login);

    boolean existeComPerfil(Perfil perfil);

    /** Conta os ativos do perfil e trava essas linhas até o fim da transação. */
    int contarAtivosTravando(Perfil perfil);

    List<Usuario> listar();
}

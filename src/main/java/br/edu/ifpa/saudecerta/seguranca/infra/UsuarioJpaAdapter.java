package br.edu.ifpa.saudecerta.seguranca.infra;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.seguranca.domain.Usuario;
import br.edu.ifpa.saudecerta.seguranca.domain.UsuarioRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.ConflitoException;
import java.util.List;
import java.util.Optional;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Repository;

@Repository
class UsuarioJpaAdapter implements UsuarioRepository {

    private final UsuarioJpaRepository jpa;

    UsuarioJpaAdapter(UsuarioJpaRepository jpa) {
        this.jpa = jpa;
    }

    @Override
    public Usuario criar(Usuario usuario) {
        UsuarioJpa u = new UsuarioJpa();
        u.login = usuario.login();
        u.senhaHash = usuario.senhaHash();
        u.perfil = usuario.perfil();
        u.vinculoId = usuario.vinculoId();
        u.ativo = usuario.ativo();
        try {
            return paraDominio(jpa.saveAndFlush(u));
        } catch (DataIntegrityViolationException e) {
            throw new ConflitoException("Já existe o login \"" + usuario.login() + "\".");
        }
    }

    @Override
    public void definirAtivo(Long id, boolean ativo) {
        jpa.atualizarAtivo(id, ativo);
    }

    @Override
    public Optional<Usuario> buscarPorId(Long id) {
        return jpa.findById(id).map(UsuarioJpaAdapter::paraDominio);
    }

    @Override
    public Optional<Usuario> buscarPorLogin(String login) {
        return jpa.findByLogin(login).map(UsuarioJpaAdapter::paraDominio);
    }

    @Override
    public boolean existeComPerfil(Perfil perfil) {
        return jpa.existsByPerfil(perfil);
    }

    @Override
    public int contarAtivosTravando(Perfil perfil) {
        return jpa.findByPerfilAndAtivoTrueOrderById(perfil).size();
    }

    @Override
    public List<Usuario> listar() {
        return jpa.findAllByOrderByLoginAsc().stream().map(UsuarioJpaAdapter::paraDominio).toList();
    }

    private static Usuario paraDominio(UsuarioJpa u) {
        return Usuario.reconstituir(u.id, u.login, u.senhaHash, u.perfil, u.vinculoId, u.ativo);
    }
}

package br.edu.ifpa.saudecerta.seguranca.application;

import br.edu.ifpa.saudecerta.cadastro.CadastroApi;
import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.seguranca.domain.Usuario;
import br.edu.ifpa.saudecerta.seguranca.domain.UsuarioRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.util.List;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Gestão de usuários e perfis (RF15). Só o administrador (ADR-004, seção 3.3 do arquitetura.md). */
@Service
@PreAuthorize("hasRole('ADMIN')")
public class UsuarioService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final CadastroApi cadastro;

    public UsuarioService(UsuarioRepository usuarios, PasswordEncoder senhas, CadastroApi cadastro) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.cadastro = cadastro;
    }

    public record UsuarioView(Long id, String login, Perfil perfil, Long vinculoId, boolean ativo) {
        static UsuarioView de(Usuario u) {
            return new UsuarioView(u.id(), u.login(), u.perfil(), u.vinculoId(), u.ativo());
        }
    }

    @Transactional
    public UsuarioView criar(String login, String senha, Perfil perfil, Long vinculoId) {
        Usuario usuario = Usuario.novo(login, senhas.encode(senha), perfil, vinculoId);
        conferirVinculo(perfil, vinculoId);
        return UsuarioView.de(usuarios.criar(usuario));
    }

    @Transactional(readOnly = true)
    public List<UsuarioView> listar() {
        return usuarios.listar().stream().map(UsuarioView::de).toList();
    }

    /**
     * Desativar impede novos logins; token já emitido vale até vencer (ADR-004, risco aceito).
     * O último administrador ativo não pode sair: ninguém mais conseguiria criar nem reativar usuários.
     */
    @Transactional
    public UsuarioView definirAtivo(Long id, boolean ativo) {
        Usuario usuario = usuarios.buscarPorId(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Usuário " + id + " não encontrado."));
        // A trava impede que dois administradores se desativem ao mesmo tempo.
        if (!ativo && usuario.ativo() && usuario.perfil() == Perfil.ADMIN
                && usuarios.contarAtivosTravando(Perfil.ADMIN) <= 1) {
            throw new RegraDeNegocioException("O último administrador ativo não pode ser desativado.");
        }
        usuarios.definirAtivo(id, ativo);
        usuario.definirAtivo(ativo);
        return UsuarioView.de(usuario);
    }

    private void conferirVinculo(Perfil perfil, Long vinculoId) {
        boolean existe = switch (perfil) {
            case PROFISSIONAL -> cadastro.buscarProfissional(vinculoId).isPresent();
            case PACIENTE -> cadastro.buscarPaciente(vinculoId).isPresent();
            default -> true;
        };
        if (!existe) {
            throw new RegraDeNegocioException(
                    (perfil == Perfil.PROFISSIONAL ? "Profissional " : "Paciente ") + vinculoId + " não existe.");
        }
    }
}

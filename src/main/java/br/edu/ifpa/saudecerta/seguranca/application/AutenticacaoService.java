package br.edu.ifpa.saudecerta.seguranca.application;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.SegurancaJwt;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.seguranca.domain.Usuario;
import br.edu.ifpa.saudecerta.seguranca.domain.UsuarioRepository;
import java.time.Instant;
import java.util.Optional;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Login (RF11): só usuário ativo recebe token (ADR-004). */
@Service
public class AutenticacaoService {

    private final UsuarioRepository usuarios;
    private final PasswordEncoder senhas;
    private final SegurancaJwt jwt;
    /** Comparado quando o login não existe, para a resposta levar o mesmo tempo e não revelar quais logins existem. */
    private final String hashFalso;

    public AutenticacaoService(UsuarioRepository usuarios, PasswordEncoder senhas, SegurancaJwt jwt) {
        this.usuarios = usuarios;
        this.senhas = senhas;
        this.jwt = jwt;
        this.hashFalso = senhas.encode("senha-que-nenhum-usuario-tem");
    }

    public record Sessao(String token, Instant expiraEm, Perfil perfil) {
    }

    @Transactional(readOnly = true)
    public Sessao entrar(String login, String senha) {
        Optional<Usuario> encontrado = usuarios.buscarPorLogin(login);
        boolean senhaConfere = senhas.matches(senha, encontrado.map(Usuario::senhaHash).orElse(hashFalso));
        Usuario usuario = encontrado.filter(u -> senhaConfere && u.ativo())
                .orElseThrow(CredenciaisInvalidasException::new);
        var emitido = jwt.emitir(new UsuarioAutenticado(usuario.id(), usuario.perfil(), usuario.vinculoId()));
        return new Sessao(emitido.token(), emitido.expiraEm(), usuario.perfil());
    }
}

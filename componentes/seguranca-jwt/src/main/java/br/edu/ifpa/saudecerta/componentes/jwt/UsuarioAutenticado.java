package br.edu.ifpa.saudecerta.componentes.jwt;

import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

/**
 * Quem faz a requisição, lido do JWT. É o principal da autenticação nos dois serviços.
 *
 * @param usuarioId  claim {@code sub}
 * @param perfil     claim {@code perfil}
 * @param vinculoId  claim {@code vinculoId}: id do profissional ou do paciente; nulo para recepção e admin
 */
public record UsuarioAutenticado(Long usuarioId, Perfil perfil, Long vinculoId) {

    public UsuarioAutenticado {
        Objects.requireNonNull(usuarioId, "usuarioId");
        Objects.requireNonNull(perfil, "perfil");
    }

    /** O usuário da requisição atual, se houver um autenticado por JWT. */
    public static Optional<UsuarioAutenticado> atual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof UsuarioAutenticado usuario) {
            return Optional.of(usuario);
        }
        return Optional.empty();
    }

    /** A autenticação que o filtro do JWT produz; os testes usam o mesmo formato para simular um usuário. */
    public Authentication comoAutenticacao(Object credencial) {
        return UsernamePasswordAuthenticationToken.authenticated(
                this, credencial, List.of(new SimpleGrantedAuthority(perfil.autoridade())));
    }
}

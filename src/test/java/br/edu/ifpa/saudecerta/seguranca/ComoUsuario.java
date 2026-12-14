package br.edu.ifpa.saudecerta.seguranca;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

/**
 * Para os testes: faz a requisição como um usuário já autenticado, no mesmo formato que o filtro do JWT
 * produz (principal {@link UsuarioAutenticado}, autoridade ROLE_PERFIL). Ex.: {@code .with(como(PROFISSIONAL, 17L))}.
 */
public final class ComoUsuario {

    public static final long USUARIO_ID = 900L;

    private ComoUsuario() {
    }

    public static RequestPostProcessor como(Perfil perfil, Long vinculoId) {
        return authentication(new UsuarioAutenticado(USUARIO_ID, perfil, vinculoId).comoAutenticacao(null));
    }

    public static RequestPostProcessor admin() {
        return como(Perfil.ADMIN, null);
    }

    /** MockMvc em que toda requisição já vai como {@code usuario}. */
    public static MockMvc mockMvc(WebApplicationContext contexto, RequestPostProcessor usuario) {
        return MockMvcBuilders.webAppContextSetup(contexto).apply(springSecurity())
                .defaultRequest(get("/").with(usuario)).build();
    }
}

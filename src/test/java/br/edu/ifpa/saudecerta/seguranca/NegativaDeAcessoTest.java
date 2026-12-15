package br.edu.ifpa.saudecerta.seguranca;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.seguranca.infra.NegativaDeAcesso;
import br.edu.ifpa.saudecerta.shared.eventos.AcessoNegado;
import br.edu.ifpa.saudecerta.shared.excecoes.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Negativa vinda de um caso de uso (@PreAuthorize, como no Prontuário da #44): vira 403 com
 * AcessoNegado publicado, e não 500 do GlobalExceptionHandler. Sem usuário, vira 401.
 */
class NegativaDeAcessoTest {

    private final List<Object> publicados = new ArrayList<>();
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(new ControllerQueNega())
            .setControllerAdvice(new NegativaDeAcesso(publicados::add, new ObjectMapper(), Clock.systemUTC()),
                    new GlobalExceptionHandler())
            .build();

    @RestController
    static class ControllerQueNega {
        @GetMapping("/t/negado")
        void negar() {
            throw new AccessDeniedException("Access Denied");
        }
    }

    @AfterEach
    void limpa() {
        SecurityContextHolder.clearContext();
    }

    @Test
    void usuarioAutenticadoRecebe403EAAuditoriaFicaSabendo() throws Exception {
        SecurityContextHolder.getContext().setAuthentication(
                new UsuarioAutenticado(7L, Perfil.RECEPCAO, null).comoAutenticacao(null));

        mvc.perform(get("/t/negado"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));

        assertThat(publicados).singleElement().isInstanceOfSatisfying(AcessoNegado.class, e -> {
            assertThat(e.usuarioId()).isEqualTo(7L);
            assertThat(e.recurso()).isEqualTo("GET /t/negado");
            assertThat(e.motivo()).isEqualTo("perfil RECEPCAO");
        });
    }

    @Test
    void semUsuarioRecebe401ENadaEPublicado() throws Exception {
        mvc.perform(get("/t/negado")).andExpect(status().isUnauthorized());

        assertThat(publicados).isEmpty();
    }
}

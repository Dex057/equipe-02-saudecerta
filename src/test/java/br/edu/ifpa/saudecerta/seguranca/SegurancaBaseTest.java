package br.edu.ifpa.saudecerta.seguranca;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.SegurancaJwt;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/** Cadeia de segurança do PR 1 da #39: tudo liberado, mas token presente é validado. */
@SpringBootTest
@AutoConfigureMockMvc
class SegurancaBaseTest {

    @Autowired MockMvc mvc;
    @Autowired SegurancaJwt jwt;

    @Test
    void semTokenContinuaLiberado() throws Exception {
        mvc.perform(get("/api/especialidades")).andExpect(status().isOk());
    }

    @Test
    void tokenValidoEAceito() throws Exception {
        String token = jwt.emitir(new UsuarioAutenticado(1L, Perfil.RECEPCAO, null)).token();

        mvc.perform(get("/api/especialidades").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk());
    }

    @Test
    void tokenInvalidoDa401() throws Exception {
        mvc.perform(get("/api/especialidades").header("Authorization", "Bearer nao-e-um-jwt"))
                .andExpect(status().isUnauthorized());
    }
}

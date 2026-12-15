package br.edu.ifpa.saudecerta.seguranca;

import static br.edu.ifpa.saudecerta.seguranca.ComoUsuario.admin;
import static br.edu.ifpa.saudecerta.seguranca.ComoUsuario.como;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.SegurancaJwt;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.seguranca.application.UsuarioService;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** Login, usuários e regras por perfil do monólito (#39; ADR-004, RF11, RF15, RN06, RNF01, RNF07). */
@SpringBootTest
@AutoConfigureMockMvc
class SegurancaTest {

    @Autowired MockMvc mvc;
    @Autowired SegurancaJwt jwt;
    @Autowired JdbcTemplate jdbc;
    @Autowired UsuarioService usuarios;

    @BeforeEach
    void limpa() {
        jdbc.update("delete from seg_usuario where login <> 'admin'");
        jdbc.update("update seg_usuario set ativo = true");
        jdbc.update("delete from aud_registro_auditoria");
        jdbc.update("delete from cad_profissional_especialidade");
        jdbc.update("delete from cad_profissional");
        jdbc.update("delete from cad_especialidade");
        jdbc.update("delete from cad_paciente");
    }

    @AfterEach
    void saiDoContexto() {
        SecurityContextHolder.clearContext();
    }

    private ResultActions postJson(String url, String corpo) throws Exception {
        return mvc.perform(post(url).with(admin()).contentType(MediaType.APPLICATION_JSON).content(corpo));
    }

    private long criar(String url, String corpo) throws Exception {
        String resposta = postJson(url, corpo).andExpect(status().isCreated()).andReturn().getResponse()
                .getContentAsString();
        return ((Number) JsonPath.read(resposta, "$.id")).longValue();
    }

    private String entrar(String login, String senha) throws Exception {
        String resposta = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"" + login + "\",\"senha\":\"" + senha + "\"}"))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(resposta, "$.token");
    }

    // ---- login (RF11)

    @Test
    void administradorInicialEntraEUsaOToken() throws Exception {
        String token = entrar("admin", "senha-do-admin-dos-testes");

        mvc.perform(get("/api/usuarios").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].login").value("admin"));
    }

    @Test
    void senhaErradaELoginInexistenteDao401ComAMesmaMensagem() throws Exception {
        for (String corpo : new String[] {"{\"login\":\"admin\",\"senha\":\"errada\"}",
                "{\"login\":\"ninguem\",\"senha\":\"errada\"}"}) {
            mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON).content(corpo))
                    .andExpect(status().isUnauthorized())
                    .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"))
                    .andExpect(jsonPath("$.mensagem").value("Login ou senha inválidos."));
        }
    }

    // ---- usuários (RF15, RNF07)

    @Test
    void adminCriaProfissionalVinculadoQueEntraComOPerfilCerto() throws Exception {
        long especialidade = criar("/api/especialidades", "{\"nome\":\"Clínica\"}");
        long profissional = criar("/api/profissionais", "{\"nome\":\"Dr. Caio\",\"especialidadeIds\":[" + especialidade + "]}");
        long usuario = criar("/api/usuarios", "{\"login\":\"caio\",\"senha\":\"senha-do-caio\","
                + "\"perfil\":\"PROFISSIONAL\",\"vinculoId\":" + profissional + "}");

        String token = entrar("caio", "senha-do-caio");
        var principal = jwt.conversor().convert(jwt.decoder().decode(token)).getPrincipal();

        assertThat(principal).isEqualTo(new UsuarioAutenticado(usuario, Perfil.PROFISSIONAL, profissional));
        // RNF07: só o hash BCrypt é gravado
        assertThat(jdbc.queryForObject("select senha_hash from seg_usuario where id = ?", String.class, usuario))
                .startsWith("$2").doesNotContain("senha-do-caio");
    }

    @Test
    void vinculoInexistenteOuIndevidoDa422ELoginRepetidoDa409() throws Exception {
        postJson("/api/usuarios", "{\"login\":\"x\",\"senha\":\"12345678\",\"perfil\":\"PACIENTE\",\"vinculoId\":999999}")
                .andExpect(status().isUnprocessableEntity());
        postJson("/api/usuarios", "{\"login\":\"x\",\"senha\":\"12345678\",\"perfil\":\"RECEPCAO\",\"vinculoId\":1}")
                .andExpect(status().isUnprocessableEntity());
        postJson("/api/usuarios", "{\"login\":\"x\",\"senha\":\"curta\",\"perfil\":\"RECEPCAO\"}")
                .andExpect(status().isBadRequest());
        postJson("/api/usuarios", "{\"login\":\"admin\",\"senha\":\"12345678\",\"perfil\":\"RECEPCAO\"}")
                .andExpect(status().isConflict());
    }

    @Test
    void usuarioDesativadoNaoEntraMais() throws Exception {
        long id = criar("/api/usuarios", "{\"login\":\"marcia\",\"senha\":\"senha-da-marcia\",\"perfil\":\"RECEPCAO\"}");
        entrar("marcia", "senha-da-marcia");

        mvc.perform(patch("/api/usuarios/" + id + "/status").with(admin())
                        .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":false}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.ativo").value(false));

        mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"login\":\"marcia\",\"senha\":\"senha-da-marcia\"}"))
                .andExpect(status().isUnauthorized());
    }

    /** Sem administrador ativo ninguém cria nem reativa usuários, e o AdministradorInicial não criaria outro. */
    @Test
    void ultimoAdministradorAtivoNaoPodeSerDesativado() throws Exception {
        long admin = jdbc.queryForObject("select id from seg_usuario where login = 'admin'", Long.class);
        long reserva = criar("/api/usuarios", "{\"login\":\"reserva\",\"senha\":\"senha-reserva\",\"perfil\":\"ADMIN\"}");

        definirAtivo(reserva, false).andExpect(status().isOk());
        definirAtivo(admin, false).andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.codigo").value("REGRA_DE_NEGOCIO"));
        entrar("admin", "senha-do-admin-dos-testes");

        // Repetir a desativação de quem já está inativo não é recusado; com outro ativo, o admin pode sair.
        definirAtivo(reserva, false).andExpect(status().isOk());
        definirAtivo(reserva, true).andExpect(status().isOk());
        definirAtivo(admin, false).andExpect(status().isOk());
    }

    private ResultActions definirAtivo(long id, boolean ativo) throws Exception {
        return mvc.perform(patch("/api/usuarios/" + id + "/status").with(admin())
                .contentType(MediaType.APPLICATION_JSON).content("{\"ativo\":" + ativo + "}"));
    }

    // ---- regras por perfil (RNF01, RN06)

    @Test
    void semTokenOuComTokenInvalidoDa401() throws Exception {
        mvc.perform(get("/api/pacientes")).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.codigo").value("NAO_AUTENTICADO"));
        mvc.perform(get("/api/pacientes").header("Authorization", "Bearer nao-e-um-jwt"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void perfilSemPermissaoDa403EFicaNaTrilhaDeAuditoria() throws Exception {
        mvc.perform(post("/api/especialidades").with(como(Perfil.RECEPCAO, null))
                        .contentType(MediaType.APPLICATION_JSON).content("{\"nome\":\"Pediatria\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.codigo").value("ACESSO_NEGADO"));
        mvc.perform(get("/api/auditoria").with(como(Perfil.PROFISSIONAL, 1L))).andExpect(status().isForbidden());

        assertThat(jdbc.queryForList("select detalhe from aud_registro_auditoria where tipo = 'ACESSO_NEGADO'",
                String.class)).hasSize(2);
    }

    @Test
    void pacienteSoLeOProprioCadastro() throws Exception {
        long ana = criar("/api/pacientes", "{\"nome\":\"Ana\",\"cpf\":\"52998224725\",\"dataNascimento\":\"1990-05-10\"}");
        long jose = criar("/api/pacientes", "{\"nome\":\"José\",\"cpf\":\"11144477735\",\"dataNascimento\":\"1980-01-01\"}");

        mvc.perform(get("/api/pacientes/" + ana).with(como(Perfil.PACIENTE, ana))).andExpect(status().isOk());
        mvc.perform(get("/api/pacientes/" + jose).with(como(Perfil.PACIENTE, ana))).andExpect(status().isForbidden());
        mvc.perform(get("/api/pacientes").with(como(Perfil.PACIENTE, ana))).andExpect(status().isForbidden());
        mvc.perform(get("/api/pacientes/" + jose).with(como(Perfil.PROFISSIONAL, 1L))).andExpect(status().isOk());
    }

    @Test
    void casoDeUsoProtegidoPorPreAuthorizeRecusaQuemNaoEAdmin() {
        SecurityContextHolder.getContext().setAuthentication(
                new UsuarioAutenticado(1L, Perfil.RECEPCAO, null).comoAutenticacao(null));

        assertThatThrownBy(() -> usuarios.listar()).isInstanceOf(AccessDeniedException.class);
    }
}

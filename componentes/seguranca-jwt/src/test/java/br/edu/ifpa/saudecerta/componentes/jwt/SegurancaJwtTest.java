package br.edu.ifpa.saudecerta.componentes.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.JwtException;

class SegurancaJwtTest {

    private static final String SEGREDO = "segredo-de-teste-com-pelo-menos-32-bytes!";
    private static final Instant AGORA = Instant.parse("2026-12-14T12:00:00Z");

    private final SegurancaJwt jwt = new SegurancaJwt(SEGREDO, Duration.ofHours(8), Clock.fixed(AGORA, ZoneOffset.UTC));

    @Test
    void tokenEmitidoVoltaComoOMesmoUsuarioComAAutoridadeDoPerfil() {
        var usuario = new UsuarioAutenticado(5L, Perfil.PROFISSIONAL, 17L);

        var emitido = jwt.emitir(usuario);
        Authentication auth = jwt.conversor().convert(jwt.decoder().decode(emitido.token()));

        assertThat(emitido.expiraEm()).isEqualTo(AGORA.plus(Duration.ofHours(8)));
        assertThat(auth.getPrincipal()).isEqualTo(usuario);
        assertThat(auth.getAuthorities()).extracting(Object::toString).containsExactly("ROLE_PROFISSIONAL");
    }

    @Test
    void recepcaoNaoTemVinculo() {
        var usuario = new UsuarioAutenticado(1L, Perfil.RECEPCAO, null);

        var auth = jwt.conversor().convert(jwt.decoder().decode(jwt.emitir(usuario).token()));

        assertThat(auth.getPrincipal()).isEqualTo(usuario);
    }

    @Test
    void tokenVencidoERecusado() {
        String token = jwt.emitir(new UsuarioAutenticado(1L, Perfil.ADMIN, null)).token();
        var noDiaSeguinte = new SegurancaJwt(SEGREDO, Duration.ofHours(8),
                Clock.fixed(AGORA.plus(Duration.ofHours(9)), ZoneOffset.UTC));

        assertThatThrownBy(() -> noDiaSeguinte.decoder().decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void tokenAssinadoComOutroSegredoERecusado() {
        var outro = new SegurancaJwt("outro-segredo-tambem-com-32-bytes-ou-mais", Duration.ofHours(8),
                Clock.fixed(AGORA, ZoneOffset.UTC));
        String token = outro.emitir(new UsuarioAutenticado(1L, Perfil.ADMIN, null)).token();

        assertThatThrownBy(() -> jwt.decoder().decode(token)).isInstanceOf(JwtException.class);
    }

    @Test
    void segredoCurtoOuAusenteImpedeASubida() {
        assertThatThrownBy(() -> new SegurancaJwt("curto", Duration.ofHours(8), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("SAUDECERTA_JWT_SEGREDO");
        assertThatThrownBy(() -> new SegurancaJwt("", Duration.ofHours(8), Clock.systemUTC()))
                .isInstanceOf(IllegalStateException.class);
    }
}

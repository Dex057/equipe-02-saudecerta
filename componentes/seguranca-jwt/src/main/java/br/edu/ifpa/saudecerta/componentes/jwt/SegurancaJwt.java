package br.edu.ifpa.saudecerta.componentes.jwt;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.oauth2.core.DelegatingOAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2Error;
import org.springframework.security.oauth2.core.OAuth2TokenValidator;
import org.springframework.security.oauth2.core.OAuth2TokenValidatorResult;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.JwtIssuerValidator;
import org.springframework.security.oauth2.jwt.JwtTimestampValidator;
import org.springframework.security.oauth2.jwt.NimbusJwtDecoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import com.nimbusds.jose.jwk.source.ImmutableSecret;

/**
 * Emite e valida o JWT do SaúdeCerta (ADR-004): HS256, segredo compartilhado entre os serviços,
 * claims {@code sub}, {@code perfil}, {@code vinculoId}, {@code iss}, {@code iat} e {@code exp}.
 */
public class SegurancaJwt {

    static final String EMISSOR = "saudecerta";
    static final int TAMANHO_MINIMO_SEGREDO = 32;

    private final JwtEncoder encoder;
    private final JwtDecoder decoder;
    private final Duration validade;
    private final Clock relogio;

    public SegurancaJwt(String segredo, Duration validade, Clock relogio) {
        if (segredo == null || segredo.getBytes(StandardCharsets.UTF_8).length < TAMANHO_MINIMO_SEGREDO) {
            throw new IllegalStateException("Defina SAUDECERTA_JWT_SEGREDO com pelo menos "
                    + TAMANHO_MINIMO_SEGREDO + " bytes (ex.: openssl rand -hex 32).");
        }
        SecretKey chave = new SecretKeySpec(segredo.getBytes(StandardCharsets.UTF_8), "HmacSHA256");
        this.encoder = new NimbusJwtEncoder(new ImmutableSecret<>(chave));
        NimbusJwtDecoder nimbus = NimbusJwtDecoder.withSecretKey(chave).macAlgorithm(MacAlgorithm.HS256).build();
        JwtTimestampValidator expiracao = new JwtTimestampValidator();
        expiracao.setClock(relogio);
        nimbus.setJwtValidator(new DelegatingOAuth2TokenValidator<>(
                expiracao, new JwtIssuerValidator(EMISSOR), SegurancaJwt::validarClaims));
        this.decoder = nimbus;
        this.validade = validade;
        this.relogio = relogio;
    }

    public TokenEmitido emitir(UsuarioAutenticado usuario) {
        Instant agora = relogio.instant();
        Instant expiraEm = agora.plus(validade);
        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .issuer(EMISSOR)
                .subject(usuario.usuarioId().toString())
                .claim("perfil", usuario.perfil().name())
                .issuedAt(agora)
                .expiresAt(expiraEm);
        if (usuario.vinculoId() != null) {
            claims.claim("vinculoId", usuario.vinculoId());
        }
        String token = encoder.encode(JwtEncoderParameters.from(
                JwsHeader.with(MacAlgorithm.HS256).build(), claims.build())).getTokenValue();
        return new TokenEmitido(token, expiraEm);
    }

    public JwtDecoder decoder() {
        return decoder;
    }

    /** Para {@code oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(...)))}. */
    public Converter<Jwt, AbstractAuthenticationToken> conversor() {
        return jwt -> (AbstractAuthenticationToken) usuarioDe(jwt).comoAutenticacao(jwt);
    }

    static UsuarioAutenticado usuarioDe(Jwt jwt) {
        Object vinculo = jwt.getClaims().get("vinculoId");
        return new UsuarioAutenticado(
                Long.valueOf(jwt.getSubject()),
                Perfil.valueOf(jwt.getClaimAsString("perfil")),
                vinculo == null ? null : ((Number) vinculo).longValue());
    }

    /** Token com claims malformadas é inválido (401), e não erro interno no conversor. */
    private static OAuth2TokenValidatorResult validarClaims(Jwt jwt) {
        try {
            usuarioDe(jwt);
            return OAuth2TokenValidatorResult.success();
        } catch (RuntimeException e) {
            return OAuth2TokenValidatorResult.failure(
                    new OAuth2Error("invalid_token", "Claims sub, perfil ou vinculoId inválidas.", null));
        }
    }

    public record TokenEmitido(String token, Instant expiraEm) {
    }
}

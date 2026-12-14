package br.edu.ifpa.saudecerta.componentes.jwt;

import java.time.Clock;
import java.time.Duration;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.security.oauth2.jwt.JwtDecoder;

/**
 * Basta pôr o componente no classpath: o serviço ganha {@link SegurancaJwt} e o {@link JwtDecoder}
 * que o {@code oauth2ResourceServer} usa. Cada serviço continua dono das próprias regras de acesso.
 */
@AutoConfiguration
public class SegurancaJwtAutoConfiguration {

    @Bean
    public SegurancaJwt segurancaJwt(
            @Value("${saudecerta.jwt.segredo:}") String segredo,
            @Value("${saudecerta.jwt.validade:8h}") Duration validade,
            ObjectProvider<Clock> relogio) {
        return new SegurancaJwt(segredo, validade, relogio.getIfAvailable(Clock::systemUTC));
    }

    @Bean
    public JwtDecoder jwtDecoder(SegurancaJwt seguranca) {
        return seguranca.decoder();
    }
}

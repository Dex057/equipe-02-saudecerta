package br.edu.ifpa.saudecerta.seguranca.infra;

import br.edu.ifpa.saudecerta.componentes.jwt.SegurancaJwt;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Cadeia de segurança do monólito (ADR-004). API stateless: sem sessão e sem CSRF; o token vem no
 * {@code Authorization: Bearer}. {@code @EnableMethodSecurity} liga o {@code @PreAuthorize} nos casos de uso.
 */
@Configuration
@EnableMethodSecurity
public class SegurancaConfig {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http, SegurancaJwt jwt) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                // Provisório (#39, PR 1): tudo liberado para não quebrar os módulos enquanto as regras não entram.
                // Token presente e inválido já dá 401.
                .authorizeHttpRequests(a -> a.anyRequest().permitAll())
                .oauth2ResourceServer(o -> o.jwt(j -> j.jwtAuthenticationConverter(jwt.conversor())))
                .build();
    }
}

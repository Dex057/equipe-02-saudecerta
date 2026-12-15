package br.edu.ifpa.saudecerta.config;

import br.edu.ifpa.saudecerta.componentes.jwt.SegurancaJwt;
import br.edu.ifpa.saudecerta.shared.excecoes.RespostaErro;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import java.nio.charset.StandardCharsets;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

@Configuration
public class SegurancaConfig {

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http, SegurancaJwt jwt,
                                          ObjectMapper objectMapper) throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(a -> a
                        .requestMatchers("/actuator/health").permitAll()
                        .requestMatchers(HttpMethod.POST, "/api/consultas")
                        .hasAnyRole("RECEPCAO", "ADMIN")
                        .requestMatchers(HttpMethod.PATCH, "/api/consultas/{id}")
                        .hasAnyRole("RECEPCAO", "ADMIN")
                        .requestMatchers(HttpMethod.POST, "/api/consultas/{id}/realizacao")
                        .hasRole("PROFISSIONAL")
                        .requestMatchers(HttpMethod.GET, "/api/profissionais/{id}/agenda")
                        .hasAnyRole("PROFISSIONAL", "RECEPCAO", "ADMIN")
                        .requestMatchers(HttpMethod.GET, "/api/consultas", "/api/consultas/{id}")
                        .authenticated()
                        .anyRequest().denyAll())
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((request, response, exception) ->
                                escreverErro(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                        "NAO_AUTENTICADO", "Autenticação necessária."))
                        .accessDeniedHandler((request, response, exception) ->
                                escreverErro(response, objectMapper, HttpStatus.FORBIDDEN,
                                        "ACESSO_NEGADO", "Perfil sem autorização para esta operação.")))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint((request, response, exception) ->
                                escreverErro(response, objectMapper, HttpStatus.UNAUTHORIZED,
                                        "NAO_AUTENTICADO", "Token inválido ou ausente."))
                        .jwt(j -> j.jwtAuthenticationConverter(jwt.conversor())))
                .build();
    }

    private static void escreverErro(HttpServletResponse response, ObjectMapper objectMapper,
                                     HttpStatus status, String codigo, String mensagem)
            throws java.io.IOException {
        response.setStatus(status.value());
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), RespostaErro.de(codigo, mensagem));
    }
}

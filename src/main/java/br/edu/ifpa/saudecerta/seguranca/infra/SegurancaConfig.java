package br.edu.ifpa.saudecerta.seguranca.infra;

import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.POST;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.SegurancaJwt;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import jakarta.servlet.DispatcherType;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationManager;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.intercept.RequestAuthorizationContext;

/**
 * Cadeia de segurança do monólito (ADR-004; perfis por rota da seção 3.4 do arquitetura.md).
 * API stateless: sem sessão e sem CSRF; o token vem no {@code Authorization: Bearer}.
 * No Cadastro, na Auditoria e nos Usuários cada rota é um caso de uso, então a regra fica aqui;
 * {@code @EnableMethodSecurity} liga o {@code @PreAuthorize} onde a decisão depende do recurso.
 */
@Configuration
@EnableMethodSecurity
public class SegurancaConfig {

    private static final String RECEPCAO = Perfil.RECEPCAO.name();
    private static final String PROFISSIONAL = Perfil.PROFISSIONAL.name();
    private static final String ADMIN = Perfil.ADMIN.name();

    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    SecurityFilterChain cadeiaDeSeguranca(HttpSecurity http, SegurancaJwt jwt, NegativaDeAcesso negativa)
            throws Exception {
        return http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e.authenticationEntryPoint(negativa).accessDeniedHandler(negativa))
                .oauth2ResourceServer(o -> o
                        .authenticationEntryPoint(negativa)
                        .accessDeniedHandler(negativa)
                        .jwt(j -> j.jwtAuthenticationConverter(jwt.conversor())))
                .authorizeHttpRequests(a -> a
                        .dispatcherTypeMatchers(DispatcherType.ERROR, DispatcherType.FORWARD).permitAll()
                        .requestMatchers(POST, "/api/auth/login").permitAll()
                        .requestMatchers(GET, "/actuator/health").permitAll()
                        // Rotas clinicas protegidas pela #44; Agenda ainda provisoria ate #41/#42.
                        .requestMatchers(POST, "/api/consultas/{id}/atendimento").hasRole(PROFISSIONAL)
                        .requestMatchers("/api/atendimentos/**", "/api/exames/**").hasRole(PROFISSIONAL)
                        .requestMatchers(GET, "/api/pacientes/{id}/prontuario")
                                .hasAnyRole(PROFISSIONAL, Perfil.PACIENTE.name())
                        // As rotas da Agenda no monolito saem na issue #41/#42.
                        .requestMatchers("/api/consultas/**", "/api/profissionais/*/agenda").permitAll()
                        // Cadastro
                        .requestMatchers(GET, "/api/pacientes").hasAnyRole(RECEPCAO, PROFISSIONAL, ADMIN)
                        .requestMatchers(GET, "/api/pacientes/{id}").access(equipeOuPacienteProprio())
                        .requestMatchers("/api/pacientes", "/api/pacientes/*").hasAnyRole(RECEPCAO, ADMIN)
                        .requestMatchers(GET, "/api/profissionais", "/api/profissionais/*", "/api/especialidades")
                                .hasAnyRole(RECEPCAO, PROFISSIONAL, ADMIN)
                        .requestMatchers("/api/profissionais/**", "/api/especialidades/**").hasRole(ADMIN)
                        // Auditoria e usuários
                        .requestMatchers("/api/auditoria/**", "/api/usuarios/**").hasRole(ADMIN)
                        .anyRequest().authenticated())
                .build();
    }

    /** RN06: recepção, profissional e admin leem qualquer paciente; o paciente, só o próprio cadastro. */
    private static AuthorizationManager<RequestAuthorizationContext> equipeOuPacienteProprio() {
        return (autenticacao, contexto) -> new AuthorizationDecision(
                autenticacao.get().getPrincipal() instanceof UsuarioAutenticado u
                        && (u.perfil() != Perfil.PACIENTE
                            || String.valueOf(u.vinculoId()).equals(contexto.getVariables().get("id"))));
    }
}

package br.edu.ifpa.saudecerta.seguranca.infra;

import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.seguranca.application.CredenciaisInvalidasException;
import br.edu.ifpa.saudecerta.shared.eventos.AcessoNegado;
import br.edu.ifpa.saudecerta.shared.excecoes.RespostaErro;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Clock;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/**
 * Um lugar só para as negativas (ADR-004, item 4): as da cadeia de filtros (regras por rota) e as do
 * {@code @PreAuthorize} nos casos de uso. Toda negativa a usuário autenticado publica {@link AcessoNegado},
 * gravado de forma síncrona pela Auditoria antes do 403 (ADR-002). Sem usuário, a resposta é 401.
 * Vem antes do GlobalExceptionHandler, que trataria AccessDeniedException como erro interno.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class NegativaDeAcesso implements AccessDeniedHandler, AuthenticationEntryPoint {

    private final ApplicationEventPublisher eventos;
    private final ObjectMapper json;
    private final Clock relogio;

    public NegativaDeAcesso(ApplicationEventPublisher eventos, ObjectMapper json, Clock relogio) {
        this.eventos = eventos;
        this.json = json;
        this.relogio = relogio;
    }

    // ---- cadeia de filtros

    @Override
    public void handle(HttpServletRequest req, HttpServletResponse resp, AccessDeniedException e) throws IOException {
        escrever(resp, negar(req));
    }

    @Override
    public void commence(HttpServletRequest req, HttpServletResponse resp, AuthenticationException e)
            throws IOException {
        escrever(resp, naoAutenticado("Token ausente, inválido ou vencido."));
    }

    // ---- @PreAuthorize e login

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<RespostaErro> negadoNoCasoDeUso(AccessDeniedException e, HttpServletRequest req) {
        return negar(req);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<RespostaErro> semAutenticacao(AuthenticationException e) {
        return naoAutenticado("Token ausente, inválido ou vencido.");
    }

    @ExceptionHandler(CredenciaisInvalidasException.class)
    ResponseEntity<RespostaErro> credenciaisInvalidas(CredenciaisInvalidasException e) {
        return naoAutenticado(e.getMessage());
    }

    private ResponseEntity<RespostaErro> negar(HttpServletRequest req) {
        var usuario = UsuarioAutenticado.atual();
        if (usuario.isEmpty()) {
            return naoAutenticado("Token ausente, inválido ou vencido.");
        }
        eventos.publishEvent(new AcessoNegado(usuario.get().usuarioId(),
                req.getMethod() + " " + req.getRequestURI(), "perfil " + usuario.get().perfil(), relogio.instant()));
        return ResponseEntity.status(HttpStatus.FORBIDDEN)
                .body(RespostaErro.de("ACESSO_NEGADO", "Seu perfil não tem acesso a este recurso."));
    }

    private static ResponseEntity<RespostaErro> naoAutenticado(String mensagem) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(RespostaErro.de("NAO_AUTENTICADO", mensagem));
    }

    private void escrever(HttpServletResponse resp, ResponseEntity<RespostaErro> resposta) throws IOException {
        resp.setStatus(resposta.getStatusCode().value());
        resp.setContentType(MediaType.APPLICATION_JSON_VALUE);
        resp.setCharacterEncoding("UTF-8");
        json.writeValue(resp.getOutputStream(), resposta.getBody());
    }
}

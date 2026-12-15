package br.edu.ifpa.saudecerta.shared.excecoes;

import jakarta.validation.ConstraintViolationException;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(RecursoNaoEncontradoException.class)
    ResponseEntity<RespostaErro> naoEncontrado(RecursoNaoEncontradoException exception) {
        return resposta(HttpStatus.NOT_FOUND, "NAO_ENCONTRADO", exception.getMessage());
    }

    @ExceptionHandler(ConflitoException.class)
    ResponseEntity<RespostaErro> conflito(ConflitoException exception) {
        return resposta(HttpStatus.CONFLICT, "CONFLITO", exception.getMessage());
    }

    @ExceptionHandler(RegraDeNegocioException.class)
    ResponseEntity<RespostaErro> regraDeNegocio(RegraDeNegocioException exception) {
        return resposta(HttpStatus.UNPROCESSABLE_ENTITY, "REGRA_DE_NEGOCIO", exception.getMessage());
    }

    @ExceptionHandler(CadastroIndisponivelException.class)
    ResponseEntity<RespostaErro> cadastroIndisponivel(CadastroIndisponivelException exception) {
        return resposta(HttpStatus.SERVICE_UNAVAILABLE, "SERVICO_INDISPONIVEL", exception.getMessage());
    }

    @ExceptionHandler(org.springframework.security.access.AccessDeniedException.class)
    ResponseEntity<RespostaErro> acessoNegado(org.springframework.security.access.AccessDeniedException exception) {
        return resposta(HttpStatus.FORBIDDEN, "ACESSO_NEGADO",
                "Perfil sem autorização para esta operação.");
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    ResponseEntity<RespostaErro> validacao(MethodArgumentNotValidException exception) {
        String campos = exception.getBindingResult().getFieldErrors().stream()
                .map(erro -> erro.getField() + ": " + erro.getDefaultMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return resposta(HttpStatus.BAD_REQUEST, "VALIDACAO", campos);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    ResponseEntity<RespostaErro> parametroInvalido(ConstraintViolationException exception) {
        String campos = exception.getConstraintViolations().stream()
                .map(violacao -> violacao.getPropertyPath() + ": " + violacao.getMessage())
                .sorted()
                .collect(Collectors.joining("; "));
        return resposta(HttpStatus.BAD_REQUEST, "VALIDACAO", campos);
    }

    @ExceptionHandler({HttpMessageNotReadableException.class, MissingServletRequestParameterException.class,
            MethodArgumentTypeMismatchException.class})
    ResponseEntity<RespostaErro> requisicaoInvalida(Exception exception) {
        return resposta(HttpStatus.BAD_REQUEST, "REQUISICAO_INVALIDA",
                "Requisição malformada ou com parâmetro inválido.");
    }

    @ExceptionHandler(NoResourceFoundException.class)
    ResponseEntity<RespostaErro> rotaInexistente(NoResourceFoundException exception) {
        return resposta(HttpStatus.NOT_FOUND, "NAO_ENCONTRADO", "Rota inexistente.");
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    ResponseEntity<RespostaErro> metodoNaoPermitido(HttpRequestMethodNotSupportedException exception) {
        HttpHeaders headers = new HttpHeaders();
        if (exception.getSupportedHttpMethods() != null) {
            headers.setAllow(exception.getSupportedHttpMethods());
        }
        return ResponseEntity.status(HttpStatus.METHOD_NOT_ALLOWED).headers(headers)
                .body(RespostaErro.de("METODO_NAO_PERMITIDO", "Método não permitido para esta rota."));
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    ResponseEntity<RespostaErro> tipoNaoSuportado(HttpMediaTypeNotSupportedException exception) {
        return resposta(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "TIPO_NAO_SUPORTADO",
                "Tipo de conteúdo não suportado.");
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<RespostaErro> inesperado(Exception exception) {
        log.error("Erro inesperado no agenda-service", exception);
        return resposta(HttpStatus.INTERNAL_SERVER_ERROR, "ERRO_INTERNO", "Erro interno.");
    }

    private static ResponseEntity<RespostaErro> resposta(HttpStatus status, String codigo, String mensagem) {
        return ResponseEntity.status(status).body(RespostaErro.de(codigo, mensagem));
    }
}

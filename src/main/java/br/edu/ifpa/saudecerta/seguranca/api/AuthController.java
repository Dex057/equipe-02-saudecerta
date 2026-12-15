package br.edu.ifpa.saudecerta.seguranca.api;

import br.edu.ifpa.saudecerta.seguranca.application.AutenticacaoService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AuthController {

    private final AutenticacaoService autenticacao;

    public AuthController(AutenticacaoService autenticacao) {
        this.autenticacao = autenticacao;
    }

    public record LoginRequest(@NotBlank String login, @NotBlank String senha) {
    }

    @PostMapping("/api/auth/login")
    public AutenticacaoService.Sessao entrar(@Valid @RequestBody LoginRequest request) {
        return autenticacao.entrar(request.login(), request.senha());
    }
}

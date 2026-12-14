package br.edu.ifpa.saudecerta.prontuario.api;

import br.edu.ifpa.saudecerta.prontuario.application.AlterarStatusExameService;
import br.edu.ifpa.saudecerta.prontuario.application.AutorizacaoProntuario;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/exames")
public class ProntuarioExameController {
    private final AlterarStatusExameService service;
    private final AutorizacaoProntuario autorizacao;

    public ProntuarioExameController(AlterarStatusExameService service,
            AutorizacaoProntuario autorizacao) {
        this.service = service;
        this.autorizacao = autorizacao;
    }

    @PatchMapping("/{id}/status")
    public ResponseEntity<Void> alterarStatus(@PathVariable("id") @Positive Long id,
            @Valid @RequestBody AlterarStatusExameRequest request) {
        Long usuarioId = autorizacao.exigirUsuarioAutorizadoParaAlterarExame(id);
        service.alterarPorTexto(id, usuarioId, request.status());
        return ResponseEntity.noContent().build();
    }
}

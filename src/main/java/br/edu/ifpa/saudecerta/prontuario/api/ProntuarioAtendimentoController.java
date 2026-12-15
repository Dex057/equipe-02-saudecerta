package br.edu.ifpa.saudecerta.prontuario.api;

import br.edu.ifpa.saudecerta.prontuario.application.AutorizacaoProntuario;
import br.edu.ifpa.saudecerta.prontuario.application.RegistrarAtendimentoFacade;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/consultas")
public class ProntuarioAtendimentoController {
    private final RegistrarAtendimentoFacade service;
    private final AutorizacaoProntuario autorizacao;

    public ProntuarioAtendimentoController(RegistrarAtendimentoFacade service,
            AutorizacaoProntuario autorizacao) {
        this.service = service;
        this.autorizacao = autorizacao;
    }

    @PostMapping("/{id}/atendimento")
    public ResponseEntity<Map<String, Long>> registrar(@PathVariable @Positive Long id,
            @Valid @RequestBody RegistrarAtendimentoRequest request) {
        Long usuarioId = autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(id);
        Long atendimentoId = service.registrar(
                id, usuarioId, request.queixa(), request.evolucao(), request.conduta());
        return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("id", atendimentoId));
    }
}

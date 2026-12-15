package br.edu.ifpa.saudecerta.prontuario.api;

import br.edu.ifpa.saudecerta.prontuario.application.AutorizacaoProntuario;
import br.edu.ifpa.saudecerta.prontuario.application.ConsultarHistoricoCompletoService;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.ResponseEntity;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api/pacientes")
public class ProntuarioHistoricoController {
    private final ConsultarHistoricoCompletoService service;
    private final AutorizacaoProntuario autorizacao;

    public ProntuarioHistoricoController(ConsultarHistoricoCompletoService service,
            AutorizacaoProntuario autorizacao) {
        this.service = service;
        this.autorizacao = autorizacao;
    }

    @GetMapping("/{id}/prontuario")
    public ResponseEntity<ConsultarHistoricoCompletoService.HistoricoResumo> consultar(
            @PathVariable @Positive Long id,
            @RequestParam(defaultValue = "0") @Min(0) int page) {
        Long usuarioId = autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(id);
        return ResponseEntity.ok(service.consultarResumo(id, usuarioId, page));
    }
}

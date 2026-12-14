package br.edu.ifpa.saudecerta.seguranca.api;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.seguranca.application.UsuarioService;
import br.edu.ifpa.saudecerta.seguranca.application.UsuarioService.UsuarioView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** RF15. Usuário não é apagado nem editado: é desativado, e a trilha de auditoria guarda o id. */
@RestController
@RequestMapping("/api/usuarios")
public class UsuarioController {

    private final UsuarioService service;

    public UsuarioController(UsuarioService service) {
        this.service = service;
    }

    /** BCrypt só considera os 72 primeiros bytes da senha. */
    public record UsuarioRequest(@NotBlank @Size(max = 60) String login,
                                 @NotBlank @Size(min = 8, max = 72) String senha,
                                 @NotNull Perfil perfil,
                                 Long vinculoId) {
    }

    public record StatusRequest(@NotNull Boolean ativo) {
    }

    @GetMapping
    public List<UsuarioView> listar() {
        return service.listar();
    }

    @PostMapping
    public ResponseEntity<UsuarioView> criar(@Valid @RequestBody UsuarioRequest r) {
        UsuarioView criado = service.criar(r.login(), r.senha(), r.perfil(), r.vinculoId());
        return ResponseEntity.created(URI.create("/api/usuarios/" + criado.id())).body(criado);
    }

    @PatchMapping("/{id}/status")
    public UsuarioView definirAtivo(@PathVariable Long id, @Valid @RequestBody StatusRequest r) {
        return service.definirAtivo(id, r.ativo());
    }
}

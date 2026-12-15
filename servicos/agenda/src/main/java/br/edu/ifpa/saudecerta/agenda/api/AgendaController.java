package br.edu.ifpa.saudecerta.agenda.api;

import br.edu.ifpa.saudecerta.agenda.ConsultaResumo;
import br.edu.ifpa.saudecerta.agenda.application.AgendaService;
import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.net.URI;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@Validated
@RestController
@RequestMapping("/api")
public class AgendaController {

    private final AgendaService agenda;

    public AgendaController(AgendaService agenda) {
        this.agenda = agenda;
    }

    @PostMapping("/consultas")
    public ResponseEntity<ConsultaResumo> marcar(
            @Valid @RequestBody MarcarConsultaRequest request,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        ConsultaResumo consulta = agenda.marcar(
                request.pacienteId(), request.profissionalId(), request.dataHora(), authorization);
        return ResponseEntity.created(URI.create("/api/consultas/" + consulta.id())).body(consulta);
    }

    @PatchMapping("/consultas/{id}")
    public ConsultaResumo atualizar(@PathVariable @Positive Long id,
                                    @Valid @RequestBody AtualizarConsultaRequest request) {
        boolean cancelar = "CANCELADA".equals(request.status());
        if (cancelar == (request.dataHora() != null)) {
            throw new RegraDeNegocioException(
                    "Informe dataHora para remarcar ou status CANCELADA para cancelar.");
        }
        return agenda.atualizar(id, request.dataHora(), cancelar);
    }

    @GetMapping("/profissionais/{id}/agenda")
    public List<LocalDateTime> agenda(
            @PathVariable @Positive Long id,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        return agenda.horariosDisponiveis(id, data, authorization);
    }

    @GetMapping("/consultas")
    public List<ConsultaResumo> buscar(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
            @RequestParam @Positive Long profissionalId,
            @RequestHeader(name = HttpHeaders.AUTHORIZATION, required = false) String authorization) {
        Optional<UsuarioAutenticado> atual = UsuarioAutenticado.atual();
        if (atual.filter(usuario -> usuario.perfil() == Perfil.PROFISSIONAL)
                .filter(usuario -> !Objects.equals(usuario.vinculoId(), profissionalId))
                .isPresent()) {
            throw new AccessDeniedException("Profissional não autorizado para esta agenda.");
        }
        Optional<UsuarioAutenticado> paciente = atual.filter(usuario -> usuario.perfil() == Perfil.PACIENTE);
        if (paciente.isPresent()) {
            return agenda.buscar(data, profissionalId, authorization,
                    paciente.map(UsuarioAutenticado::vinculoId).orElse(null));
        }
        return agenda.buscar(data, profissionalId, authorization);
    }

    @GetMapping("/consultas/{id}")
    public ConsultaResumo buscarConsulta(@PathVariable @Positive Long id) {
        ConsultaResumo consulta = agenda.buscarConsulta(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        UsuarioAutenticado.atual().ifPresent(usuario -> {
            if (usuario.perfil() == Perfil.PACIENTE
                    && !Objects.equals(usuario.vinculoId(), consulta.pacienteId())) {
                throw new AccessDeniedException("Paciente não autorizado para esta consulta.");
            }
            if (usuario.perfil() == Perfil.PROFISSIONAL
                    && !Objects.equals(usuario.vinculoId(), consulta.profissionalId())) {
                throw new AccessDeniedException("Profissional não autorizado para esta consulta.");
            }
        });
        return consulta;
    }

    @PostMapping("/consultas/{id}/realizacao")
    public ConsultaResumo marcarRealizada(@PathVariable @Positive Long id) {
        ConsultaResumo consulta = agenda.buscarConsulta(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        UsuarioAutenticado.atual()
                .filter(usuario -> usuario.perfil() == Perfil.PROFISSIONAL)
                .filter(usuario -> !Objects.equals(usuario.vinculoId(), consulta.profissionalId()))
                .ifPresent(usuario -> {
                    throw new AccessDeniedException("Profissional não autorizado para esta consulta.");
                });
        return agenda.marcarRealizada(id);
    }
}

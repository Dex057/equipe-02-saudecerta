package br.edu.ifpa.saudecerta.agenda.application;

import br.edu.ifpa.saudecerta.agenda.ConsultaResumo;
import br.edu.ifpa.saudecerta.agenda.domain.Consulta;
import br.edu.ifpa.saudecerta.agenda.domain.ConsultaRepository;
import br.edu.ifpa.saudecerta.agenda.domain.StatusConsulta;
import br.edu.ifpa.saudecerta.agenda.domain.ValidadorDeConflito;
import br.edu.ifpa.saudecerta.agenda.domain.ValidadorDeDisponibilidade;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AgendaService {

    private final ConsultaRepository consultas;
    private final CadastroPort cadastro;
    private final Clock clock;
    private final ValidadorDeConflito validadorDeConflito;
    private final ValidadorDeDisponibilidade validadorDeDisponibilidade = new ValidadorDeDisponibilidade();

    public AgendaService(ConsultaRepository consultas, CadastroPort cadastro, Clock clock) {
        this.consultas = consultas;
        this.cadastro = cadastro;
        this.clock = clock;
        this.validadorDeConflito = new ValidadorDeConflito(consultas);
    }

    @Transactional
    public ConsultaResumo marcar(Long pacienteId, Long profissionalId, LocalDateTime dataHora,
                                 String authorization) {
        validarPaciente(pacienteId, authorization);
        validarProfissional(profissionalId, authorization);
        validadorDeDisponibilidade.validar(dataHora);
        validadorDeConflito.validarConflito(profissionalId, dataHora, null);
        return resumo(consultas.salvar(Consulta.agendada(pacienteId, profissionalId, dataHora)));
    }

    @Transactional
    public ConsultaResumo atualizar(Long id, LocalDateTime dataHora, boolean cancelar) {
        Consulta consulta = consultas.buscarParaAtualizacao(id)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        if (cancelar) {
            consulta.cancelar();
        } else {
            validadorDeDisponibilidade.validar(dataHora);
            validadorDeConflito.validarConflito(consulta.getProfissionalId(), dataHora, id);
            consulta.remarcar(dataHora);
        }
        return resumo(consultas.salvar(consulta));
    }

    @Transactional(readOnly = true)
    public List<ConsultaResumo> buscar(LocalDate data, Long profissionalId, String authorization) {
        return buscar(data, profissionalId, authorization, null);
    }

    @Transactional(readOnly = true)
    public List<ConsultaResumo> buscar(LocalDate data, Long profissionalId, String authorization,
                                       Long pacienteId) {
        if (pacienteId == null) {
            validarProfissional(profissionalId, authorization);
        }
        return consultas.buscarPorProfissionalEData(profissionalId, data).stream()
                .filter(consulta -> pacienteId == null
                        || Objects.equals(consulta.getPacienteId(), pacienteId))
                .map(AgendaService::resumo)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LocalDateTime> horariosDisponiveis(Long profissionalId, LocalDate data, String authorization) {
        validarProfissional(profissionalId, authorization);
        List<LocalDateTime> ocupados = consultas.buscarPorProfissionalEData(profissionalId, data).stream()
                .filter(consulta -> consulta.getStatus() == StatusConsulta.AGENDADA)
                .map(Consulta::getDataHora)
                .toList();
        return validadorDeDisponibilidade.gerarHorarios(data).stream()
                .filter(horario -> !ocupados.contains(horario))
                .toList();
    }

    @Transactional(readOnly = true)
    public Optional<ConsultaResumo> buscarConsulta(Long id) {
        return consultas.buscar(id).map(AgendaService::resumo);
    }

    @Transactional
    public ConsultaResumo marcarRealizada(Long consultaId) {
        Consulta consulta = consultas.buscarParaAtualizacao(consultaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        if (consulta.getStatus() != StatusConsulta.REALIZADA) {
            consulta.marcarRealizada(LocalDate.now(clock));
            consulta = consultas.salvar(consulta);
        }
        return resumo(consulta);
    }

    private void validarPaciente(Long id, String authorization) {
        if (!cadastro.pacienteAtivo(id, authorization)) {
            throw new RegraDeNegocioException("Paciente não encontrado ou inativo.");
        }
    }

    private void validarProfissional(Long id, String authorization) {
        if (!cadastro.profissionalAtivo(id, authorization)) {
            throw new RegraDeNegocioException("Profissional não encontrado ou inativo.");
        }
    }

    private static ConsultaResumo resumo(Consulta consulta) {
        return new ConsultaResumo(consulta.getId(), consulta.getPacienteId(), consulta.getProfissionalId(),
                consulta.getDataHora(), consulta.getStatus().name());
    }
}

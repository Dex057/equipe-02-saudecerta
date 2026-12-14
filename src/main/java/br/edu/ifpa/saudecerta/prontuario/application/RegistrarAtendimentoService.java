package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.prontuario.domain.Atendimento;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.prontuario.domain.ProntuarioRepository;
import br.edu.ifpa.saudecerta.shared.eventos.AtendimentoRegistrado;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.time.Instant;
import java.util.Objects;
import org.springframework.context.ApplicationEventPublisher;

/**
 * Caso de uso chamado dentro da transação do RegistrarAtendimentoFacade.
 * A chamada HTTP à Agenda ocorre por último. Se falhar, a exceção reverte a transação local.
 */
public class RegistrarAtendimentoService {

    private final ConsultaPort consultas;
    private final ProntuarioRepository prontuarios;
    private final AtendimentoRepository atendimentos;
    private final ApplicationEventPublisher eventos;

    public RegistrarAtendimentoService(ConsultaPort consultas,
            ProntuarioRepository prontuarios,
            AtendimentoRepository atendimentos,
            ApplicationEventPublisher eventos) {
        this.consultas = Objects.requireNonNull(consultas);
        this.prontuarios = Objects.requireNonNull(prontuarios);
        this.atendimentos = Objects.requireNonNull(atendimentos);
        this.eventos = Objects.requireNonNull(eventos);
    }

    public Atendimento registrar(Long consultaId, Long usuarioId,
            String queixa, String evolucao, String conduta) {
        if (consultaId == null || consultaId <= 0) {
            throw new IllegalArgumentException("Consulta inválida.");
        }
        if (usuarioId != null && usuarioId <= 0) {
            throw new IllegalArgumentException("Usuário inválido.");
        }
        // A realização remota agora é idempotente: a duplicidade é rejeitada localmente (RN05).
        if (atendimentos.existePorConsultaId(consultaId)) {
            throw new RegraDeNegocioException("Já existe atendimento para esta consulta.");
        }

        ConsultaResumo consulta = consultas.buscarConsulta(consultaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        if (consulta.pacienteId() == null || consulta.pacienteId() <= 0) {
            throw new RegraDeNegocioException("Consulta sem paciente válido.");
        }

        Long prontuarioId = prontuarios.buscarOuCriarPorPaciente(consulta.pacienteId());
        Atendimento salvo = atendimentos.inserir(new Atendimento(
                null, prontuarioId, consultaId, queixa, evolucao, conduta, Instant.now()));

        // O listener de escrita registra auditoria na mesma transação local.
        eventos.publishEvent(new AtendimentoRegistrado(
                salvo.getId(), consulta.pacienteId(), usuarioId, "ATENDIMENTO", salvo.getDataHora()));

        // Última operação: se a Agenda rejeitar 422 ou estiver fora 503, desfaz a escrita local.
        // O risco residual inverso (resposta 200 e falha no commit local) está documentado no ADR-007.
        consultas.marcarRealizada(consultaId);
        return salvo;
    }
}

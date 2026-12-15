package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.prontuario.domain.Atendimento;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.prontuario.domain.ProntuarioRepository;
import br.edu.ifpa.saudecerta.shared.eventos.AtendimentoRegistrado;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import org.springframework.context.ApplicationEventPublisher;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class RegistrarAtendimentoServiceTest {
    private ConsultaPort consultas;
    private ProntuarioRepository prontuarios;
    private AtendimentoRepository atendimentos;
    private ApplicationEventPublisher eventos;
    private RegistrarAtendimentoService service;

    @BeforeEach
    void preparar() {
        consultas = mock(ConsultaPort.class);
        prontuarios = mock(ProntuarioRepository.class);
        atendimentos = mock(AtendimentoRepository.class);
        eventos = mock(ApplicationEventPublisher.class);
        service = new RegistrarAtendimentoService(consultas, prontuarios, atendimentos, eventos);
    }

    private ConsultaResumo consulta() {
        return new ConsultaResumo(800L, 100L, 50L,
                LocalDateTime.of(2026, 11, 19, 10, 0), "AGENDADA");
    }

    private void prepararAtendimento() {
        when(consultas.buscarConsulta(800L)).thenReturn(Optional.of(consulta()));
        when(prontuarios.buscarOuCriarPorPaciente(100L)).thenReturn(20L);
        when(atendimentos.inserir(any(Atendimento.class))).thenAnswer(chamada -> {
            Atendimento recebido = chamada.getArgument(0);
            return new Atendimento(300L, recebido.getProntuarioId(), recebido.getConsultaId(),
                    recebido.getQueixa(), recebido.getEvolucao(), recebido.getConduta(), recebido.getDataHora());
        });
    }

    @Test
    void gravaAntesDeChamarRealizacaoRemota() {
        prepararAtendimento();
        Atendimento salvo = service.registrar(800L, 10L, "Dor abdominal", "Consciente", "Exames");
        assertEquals(300L, salvo.getId());
        InOrder ordem = inOrder(consultas, prontuarios, atendimentos, eventos);
        ordem.verify(atendimentos).existePorConsultaId(800L);
        ordem.verify(consultas).buscarConsulta(800L);
        ordem.verify(prontuarios).buscarOuCriarPorPaciente(100L);
        ordem.verify(atendimentos).inserir(any(Atendimento.class));
        ordem.verify(eventos).publishEvent(any(AtendimentoRegistrado.class));
        ordem.verify(consultas).marcarRealizada(800L);
        ordem.verifyNoMoreInteractions();
    }

    @Test
    void segundoAtendimentoE422SemChamarAgenda() {
        when(atendimentos.existePorConsultaId(800L)).thenReturn(true);
        assertThrows(RegraDeNegocioException.class,
                () -> service.registrar(800L, 10L, "Dor", "Consciente", "Exames"));
        verifyNoInteractions(consultas, prontuarios, eventos);
        verify(atendimentos, never()).inserir(any());
    }

    @Test
    void consultaInexistenteE404SemPersistir() {
        when(consultas.buscarConsulta(999L)).thenReturn(Optional.empty());
        assertThrows(RecursoNaoEncontradoException.class,
                () -> service.registrar(999L, 10L, "Dor", "Consciente", "Exames"));
        verify(atendimentos, never()).inserir(any());
        verify(consultas, never()).marcarRealizada(anyLong());
        verifyNoInteractions(prontuarios, eventos);
    }

    @Test
    void falhaRemotaAconteceAposInsercaoEPropagaExcecaoParaRollbackDaFacade() {
        prepararAtendimento();
        doThrow(new AgendaIndisponivelException("Agenda indisponível."))
                .when(consultas).marcarRealizada(800L);
        assertThrows(AgendaIndisponivelException.class,
                () -> service.registrar(800L, 10L, "Dor", "Consciente", "Exames"));
        verify(atendimentos).inserir(any(Atendimento.class));
        verify(eventos).publishEvent(any(AtendimentoRegistrado.class));
        verify(consultas).marcarRealizada(800L);
    }

    @Test
    void agendaRejeitaConsultaFuturaCom422() {
        prepararAtendimento();
        doThrow(new RegraDeNegocioException("Consulta futura."))
                .when(consultas).marcarRealizada(800L);
        assertThrows(RegraDeNegocioException.class,
                () -> service.registrar(800L, null, "Dor", "Consciente", "Exames"));
    }
}

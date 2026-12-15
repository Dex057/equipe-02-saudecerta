package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.prontuario.domain.ProntuarioRepository;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

/** Verifica rollback REAL no H2, não só a propagação da exceção no teste unitário. */
@SpringBootTest
class ProntuarioTransacaoRemotaTest {
    private static final Long CONSULTA_ID = 9123456L;
    private static final Long PACIENTE_ID = 9234567L;

    @Autowired RegistrarAtendimentoFacade facade;
    @Autowired AtendimentoRepository atendimentos;
    @Autowired ProntuarioRepository prontuarios;
    @MockBean ConsultaPort consultas;

    @Test
    void erroDaAgendaReverteAtendimentoEProntuario() {
        when(consultas.buscarConsulta(CONSULTA_ID)).thenReturn(Optional.of(
                new ConsultaResumo(CONSULTA_ID, PACIENTE_ID, 17L,
                        LocalDateTime.of(2026, 12, 1, 9, 0), "AGENDADA")));
        doThrow(new AgendaIndisponivelException("Agenda indisponível."))
                .when(consultas).marcarRealizada(CONSULTA_ID);

        assertThrows(AgendaIndisponivelException.class,
                () -> facade.registrar(CONSULTA_ID, 7L, "Dor", "Estável", "Repouso"));

        assertFalse(atendimentos.existePorConsultaId(CONSULTA_ID));
        assertTrue(prontuarios.buscarIdPorPaciente(PACIENTE_ID).isEmpty());
        verify(consultas).marcarRealizada(CONSULTA_ID);
    }
}

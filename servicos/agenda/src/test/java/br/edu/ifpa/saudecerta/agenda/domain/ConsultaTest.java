package br.edu.ifpa.saudecerta.agenda.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class ConsultaTest {

    private static final LocalDate HOJE = LocalDate.of(2026, 1, 5);

    @Test
    void realizacaoRepetidaMantemConsultaRealizada() {
        Consulta consulta = Consulta.agendada(1L, 10L, HOJE.atTime(8, 0));

        consulta.marcarRealizada(HOJE);
        consulta.marcarRealizada(HOJE);

        assertEquals(StatusConsulta.REALIZADA, consulta.getStatus());
    }

    @Test
    void consultaFuturaNaoPodeSerRealizadaENemCanceladaDepoisDeRealizada() {
        Consulta futura = Consulta.agendada(1L, 10L, HOJE.plusDays(1).atTime(8, 0));
        assertThrows(RegraDeNegocioException.class, () -> futura.marcarRealizada(HOJE));

        Consulta realizada = Consulta.agendada(1L, 10L, LocalDateTime.of(HOJE, java.time.LocalTime.of(8, 0)));
        realizada.marcarRealizada(HOJE);
        assertThrows(RegraDeNegocioException.class, realizada::cancelar);
    }
}

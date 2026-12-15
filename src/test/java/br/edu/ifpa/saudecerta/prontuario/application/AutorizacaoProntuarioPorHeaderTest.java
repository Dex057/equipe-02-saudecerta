package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.prontuario.domain.Atendimento;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutorizacaoProntuarioPorHeaderTest {
    @AfterEach
    void limparContexto() {
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void headerAusenteRetornaUsuarioNulo() {
        prepararRequisicao(null);
        var autorizacao = new AutorizacaoProntuarioPorHeader(
                mock(AtendimentoRepository.class), mock(ConsultaPort.class));
        assertNull(autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(10L));
        assertNull(autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(20L));
        assertNull(autorizacao.exigirUsuarioAutorizadoParaAlterarExame(30L));
    }

    @Test
    void headerValidoEObtido() {
        prepararRequisicao("15");
        var autorizacao = new AutorizacaoProntuarioPorHeader(
                mock(AtendimentoRepository.class), mock(ConsultaPort.class));
        assertEquals(Long.valueOf(15L), autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(10L));
    }

    @Test
    void headerInvalidoERejeitado() {
        prepararRequisicao("invalido");
        var autorizacao = new AutorizacaoProntuarioPorHeader(
                mock(AtendimentoRepository.class), mock(ConsultaPort.class));
        assertThrows(RegraDeNegocioException.class,
                () -> autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(10L));
    }

    @Test
    void complementoConsultaProfissionalDaAgendaPelaPortaLocal() {
        prepararRequisicao("15");
        AtendimentoRepository repo = mock(AtendimentoRepository.class);
        ConsultaPort consultas = mock(ConsultaPort.class);
        when(repo.buscarPorId(40L)).thenReturn(Optional.of(new Atendimento(
                40L, 20L, 30L, "Queixa", "Evolução", "Conduta", Instant.now())));
        when(consultas.buscarConsulta(30L)).thenReturn(Optional.of(new ConsultaResumo(
                30L, 50L, 60L, LocalDateTime.now(), "AGENDADA")));
        var autorizacao = new AutorizacaoProntuarioPorHeader(repo, consultas);
        var resultado = autorizacao.exigirProfissionalAutorizadoParaComplementarAtendimento(40L);
        assertEquals(Long.valueOf(60L), resultado.profissionalId());
        assertEquals(Long.valueOf(15L), resultado.usuarioId());
    }

    private void prepararRequisicao(String usuarioId) {
        MockHttpServletRequest req = new MockHttpServletRequest();
        if (usuarioId != null) {
            req.addHeader("X-Usuario-Id", usuarioId);
        }
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(req));
    }
}

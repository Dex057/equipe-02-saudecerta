package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.prontuario.domain.Atendimento;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.Optional;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.context.SecurityContextHolder;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AutorizacaoProntuarioPorTokenTest {
    private final AtendimentoRepository atendimentos = mock(AtendimentoRepository.class);
    private final ConsultaPort consultas = mock(ConsultaPort.class);
    private final AutorizacaoProntuarioPorToken autorizacao =
            new AutorizacaoProntuarioPorToken(atendimentos, consultas);

    @AfterEach
    void limpar() {
        SecurityContextHolder.clearContext();
    }

    private void autenticar(Perfil perfil, long usuarioId, Long vinculoId) {
        SecurityContextHolder.getContext().setAuthentication(
                new UsuarioAutenticado(usuarioId, perfil, vinculoId).comoAutenticacao(null));
    }

    @Test
    void profissionalPodeRegistrarEAjustarExameComIdDoJwt() {
        autenticar(Perfil.PROFISSIONAL, 901L, 17L);
        when(consultas.buscarConsulta(80L)).thenReturn(Optional.of(new ConsultaResumo(
                80L, 55L, 17L, LocalDateTime.of(2026, 12, 1, 9, 0), "AGENDADA")));
        assertEquals(Long.valueOf(901L), autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(80L));
        assertEquals(Long.valueOf(901L), autorizacao.exigirUsuarioAutorizadoParaAlterarExame(91L));
    }

    @Test
    void profissional18NaoRegistraConsultaDoProfissional17() {
        when(consultas.buscarConsulta(80L)).thenReturn(Optional.of(new ConsultaResumo(
                80L, 55L, 17L, LocalDateTime.of(2026, 12, 1, 9, 0), "AGENDADA")));
        autenticar(Perfil.PROFISSIONAL, 902L, 18L);

        assertThrows(AccessDeniedException.class,
                () -> autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(80L));
        verify(consultas).buscarConsulta(80L);
        verifyNoInteractions(atendimentos);
    }

    @Test
    void semAutenticacaoNaoAutorizaOperacaoClinica() {
        assertThrows(AccessDeniedException.class,
                () -> autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(80L));
        assertThrows(AccessDeniedException.class,
                () -> autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(1L));
    }

    @Test
    void recepcaoAdminEPacienteNaoPodemEscrever() {
        for (Perfil perfil : new Perfil[] { Perfil.RECEPCAO, Perfil.ADMIN, Perfil.PACIENTE }) {
            autenticar(perfil, 901L, perfil == Perfil.PACIENTE ? 55L : null);
            assertThrows(AccessDeniedException.class,
                    () -> autorizacao.exigirUsuarioAutorizadoParaRegistrarAtendimento(80L));
            assertThrows(AccessDeniedException.class,
                    () -> autorizacao.exigirUsuarioAutorizadoParaAlterarExame(91L));
            assertThrows(AccessDeniedException.class,
                    () -> autorizacao.exigirProfissionalAutorizadoParaComplementarAtendimento(100L));
        }
        verifyNoInteractions(atendimentos, consultas);
    }

    @Test
    void pacienteLeSomenteProprioHistoricoEProfissionalPodeLerQualquerUm() {
        autenticar(Perfil.PACIENTE, 903L, 55L);
        assertEquals(Long.valueOf(903L), autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(55L));
        assertThrows(AccessDeniedException.class,
                () -> autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(56L));
        autenticar(Perfil.PROFISSIONAL, 902L, 17L);
        assertEquals(Long.valueOf(902L), autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(56L));
    }

    @Test
    void recepcaoEAdminNaoLeemConteudoClinico() {
        for (Perfil perfil : new Perfil[] { Perfil.RECEPCAO, Perfil.ADMIN }) {
            autenticar(perfil, 904L, null);
            assertThrows(AccessDeniedException.class,
                    () -> autorizacao.exigirUsuarioAutorizadoParaConsultarHistorico(55L));
        }
    }

    @Test
    void complementoPermiteSomenteProfissionalDaConsultaEAuditaUsuarioDoJwt() {
        when(atendimentos.buscarPorId(100L)).thenReturn(Optional.of(new Atendimento(
                100L, 20L, 80L, "Dor", "Estavel", "Repouso", Instant.now())));
        when(consultas.buscarConsulta(80L)).thenReturn(Optional.of(new ConsultaResumo(
                80L, 55L, 17L, LocalDateTime.of(2026, 12, 1, 9, 0), "REALIZADA")));
        autenticar(Perfil.PROFISSIONAL, 905L, 18L);
        assertThrows(AccessDeniedException.class,
                () -> autorizacao.exigirProfissionalAutorizadoParaComplementarAtendimento(100L));
        autenticar(Perfil.PROFISSIONAL, 906L, 17L);
        var autorizado = autorizacao.exigirProfissionalAutorizadoParaComplementarAtendimento(100L);
        assertEquals(Long.valueOf(17L), autorizado.profissionalId());
        assertEquals(Long.valueOf(906L), autorizado.usuarioId());
    }

    @Test
    void atendimentoInexistenteResponde404EmVezDe403ParaProfissional() {
        autenticar(Perfil.PROFISSIONAL, 901L, 17L);
        assertThrows(RecursoNaoEncontradoException.class,
                () -> autorizacao.exigirProfissionalAutorizadoParaComplementarAtendimento(999999L));
    }
}

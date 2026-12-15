package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Autorização de casos de uso clínicos com identidade validada pelo JWT (RF11, RN06). */
@Component
public class AutorizacaoProntuarioPorToken implements AutorizacaoProntuario {

    private final AtendimentoRepository atendimentos;
    private final ConsultaPort consultas;

    public AutorizacaoProntuarioPorToken(AtendimentoRepository atendimentos, ConsultaPort consultas) {
        this.atendimentos = Objects.requireNonNull(atendimentos);
        this.consultas = Objects.requireNonNull(consultas);
    }

    @Override
    public Long exigirUsuarioAutorizadoParaRegistrarAtendimento(Long consultaId) {
        UsuarioAutenticado usuario = exigirProfissional();
        exigirProfissionalDaConsulta(usuario, consultaId);
        return usuario.usuarioId();
    }

    @Override
    public Long exigirUsuarioAutorizadoParaAlterarExame(Long exameId) {
        return exigirProfissional().usuarioId();
    }

    @Override
    public Long exigirUsuarioAutorizadoParaConsultarHistorico(Long pacienteId) {
        UsuarioAutenticado usuario = usuarioAtual();
        if (usuario.perfil() == Perfil.PROFISSIONAL ||
                (usuario.perfil() == Perfil.PACIENTE && Objects.equals(usuario.vinculoId(), pacienteId))) {
            return usuario.usuarioId();
        }
        throw new AccessDeniedException("Sem permissão para consultar este prontuário.");
    }

    @Override
    public ProfissionalAutorizado exigirProfissionalAutorizadoParaComplementarAtendimento(Long atendimentoId) {
        UsuarioAutenticado usuario = exigirProfissional();
        var atendimento = atendimentos.buscarPorId(atendimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atendimento não encontrado."));
        exigirProfissionalDaConsulta(usuario, atendimento.getConsultaId());
        return new ProfissionalAutorizado(usuario.vinculoId(), usuario.usuarioId());
    }

    private void exigirProfissionalDaConsulta(UsuarioAutenticado usuario, Long consultaId) {
        var consulta = consultas.buscarConsulta(consultaId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        if (consulta.profissionalId() == null || consulta.profissionalId() <= 0) {
            throw new RegraDeNegocioException("Consulta sem profissional válido.");
        }
        if (!Objects.equals(usuario.vinculoId(), consulta.profissionalId())) {
            throw new AccessDeniedException("Somente o profissional da consulta pode realizar esta operação.");
        }
    }

    private static UsuarioAutenticado exigirProfissional() {
        UsuarioAutenticado usuario = usuarioAtual();
        if (usuario.perfil() != Perfil.PROFISSIONAL || usuario.vinculoId() == null) {
            throw new AccessDeniedException("Esta operação exige perfil profissional vinculado.");
        }
        return usuario;
    }

    private static UsuarioAutenticado usuarioAtual() {
        return UsuarioAutenticado.atual()
                .orElseThrow(() -> new AccessDeniedException("Autenticação obrigatória."));
    }
}

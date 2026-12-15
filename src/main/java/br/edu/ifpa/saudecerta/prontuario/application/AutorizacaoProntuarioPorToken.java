package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.componentes.jwt.Perfil;
import br.edu.ifpa.saudecerta.componentes.jwt.UsuarioAutenticado;
import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import java.util.Objects;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Autorizacao de casos de uso clinicos com identidade validada pelo JWT (RF11, RN06). */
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
        return exigirProfissional().usuarioId();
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
        throw new AccessDeniedException("Sem permissao para consultar este prontuario.");
    }

    @Override
    public ProfissionalAutorizado exigirProfissionalAutorizadoParaComplementarAtendimento(Long atendimentoId) {
        UsuarioAutenticado usuario = exigirProfissional();
        var atendimento = atendimentos.buscarPorId(atendimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atendimento nao encontrado."));
        var consulta = consultas.buscarConsulta(atendimento.getConsultaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta nao encontrada."));
        if (consulta.profissionalId() == null || consulta.profissionalId() <= 0) {
            throw new RegraDeNegocioException("Consulta sem profissional valido.");
        }
        if (!Objects.equals(usuario.vinculoId(), consulta.profissionalId())) {
            throw new AccessDeniedException("Somente o profissional da consulta pode complementar.");
        }
        return new ProfissionalAutorizado(usuario.vinculoId(), usuario.usuarioId());
    }

    private static UsuarioAutenticado exigirProfissional() {
        UsuarioAutenticado usuario = usuarioAtual();
        if (usuario.perfil() != Perfil.PROFISSIONAL || usuario.vinculoId() == null) {
            throw new AccessDeniedException("Esta operacao exige perfil profissional vinculado.");
        }
        return usuario;
    }

    private static UsuarioAutenticado usuarioAtual() {
        return UsuarioAutenticado.atual()
                .orElseThrow(() -> new AccessDeniedException("Autenticacao obrigatoria."));
    }
}

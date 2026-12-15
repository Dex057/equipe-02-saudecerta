package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.shared.excecoes.RecursoNaoEncontradoException;
import br.edu.ifpa.saudecerta.shared.excecoes.RegraDeNegocioException;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * Identificação SOMENTE PARA PROTÓTIPO. X-Usuario-Id pode ser forjado; não é autenticação.
 * A issue #44 substituirá este componente por AutorizacaoProntuarioPorToken.
 */
@Component
public class AutorizacaoProntuarioPorHeader implements AutorizacaoProntuario {
    private final AtendimentoRepository atendimentos;
    private final ConsultaPort consultas;

    public AutorizacaoProntuarioPorHeader(AtendimentoRepository atendimentos, ConsultaPort consultas) {
        this.atendimentos = atendimentos;
        this.consultas = consultas;
    }

    @Override
    public Long exigirUsuarioAutorizadoParaRegistrarAtendimento(Long consultaId) {
        return usuarioIdDoHeader();
    }

    @Override
    public Long exigirUsuarioAutorizadoParaAlterarExame(Long exameId) {
        return usuarioIdDoHeader();
    }

    @Override
    public Long exigirUsuarioAutorizadoParaConsultarHistorico(Long pacienteId) {
        return usuarioIdDoHeader();
    }

    @Override
    public ProfissionalAutorizado exigirProfissionalAutorizadoParaComplementarAtendimento(Long atendimentoId) {
        var atendimento = atendimentos.buscarPorId(atendimentoId)
                .orElseThrow(() -> new RecursoNaoEncontradoException("Atendimento não encontrado."));
        var consulta = consultas.buscarConsulta(atendimento.getConsultaId())
                .orElseThrow(() -> new RecursoNaoEncontradoException("Consulta não encontrada."));
        if (consulta.profissionalId() == null || consulta.profissionalId() <= 0) {
            throw new RegraDeNegocioException("Consulta sem profissional válido.");
        }
        return new ProfissionalAutorizado(consulta.profissionalId(), usuarioIdDoHeader());
    }

    private Long usuarioIdDoHeader() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes servlet)) {
            return null;
        }
        String valor = servlet.getRequest().getHeader("X-Usuario-Id");
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            long id = Long.parseLong(valor.trim());
            if (id <= 0) {
                throw new NumberFormatException("ID não positivo");
            }
            return id;
        } catch (NumberFormatException e) {
            throw new RegraDeNegocioException("X-Usuario-Id deve conter um número positivo.");
        }
    }
}

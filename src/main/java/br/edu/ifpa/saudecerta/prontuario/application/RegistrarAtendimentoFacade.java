package br.edu.ifpa.saudecerta.prontuario.application;

import br.edu.ifpa.saudecerta.prontuario.domain.AtendimentoRepository;
import br.edu.ifpa.saudecerta.prontuario.domain.ProntuarioRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Fronteira transacional do caso de uso: cobre inserção, auditoria e chamada remota. */
@Service
public class RegistrarAtendimentoFacade {
    private final ConsultaPort consultas;
    private final ProntuarioRepository prontuarios;
    private final AtendimentoRepository atendimentos;
    private final ApplicationEventPublisher eventos;

    public RegistrarAtendimentoFacade(ConsultaPort consultas,
            ProntuarioRepository prontuarios,
            AtendimentoRepository atendimentos,
            ApplicationEventPublisher eventos) {
        this.consultas = consultas;
        this.prontuarios = prontuarios;
        this.atendimentos = atendimentos;
        this.eventos = eventos;
    }

    @Transactional
    public Long registrar(Long consultaId, Long usuarioId, String queixa,
            String evolucao, String conduta) {
        return new RegistrarAtendimentoService(consultas, prontuarios, atendimentos, eventos)
                .registrar(consultaId, usuarioId, queixa, evolucao, conduta).getId();
    }
}

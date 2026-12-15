package br.edu.ifpa.saudecerta.prontuario.domain;

import java.util.List;
import java.util.Optional;

public interface AtendimentoRepository {
    Atendimento inserir(Atendimento atendimento);
    Optional<Atendimento> buscarPorId(Long id);
    /** RN05: a mesma consulta só pode ter um atendimento, mesmo com /realizacao idempotente. */
    boolean existePorConsultaId(Long consultaId);
    List<Atendimento> buscarPaginaPorProntuario(Long prontuarioId, int pagina, int tamanho);
    long contarPorProntuario(Long prontuarioId);
}

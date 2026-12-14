package br.edu.ifpa.saudecerta.prontuario.infra;

import jakarta.persistence.EntityManager;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
public class AtendimentoJpaRepository {
    private final EntityManager entityManager;

    public AtendimentoJpaRepository(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Transactional
    public AtendimentoEntity inserir(AtendimentoEntity atendimento) {
        Objects.requireNonNull(atendimento, "Atendimento obrigatório.");
        entityManager.persist(atendimento);
        entityManager.flush();
        return atendimento;
    }

    @Transactional(readOnly = true)
    public Optional<AtendimentoEntity> buscarPorId(Long id) {
        return Optional.ofNullable(entityManager.find(AtendimentoEntity.class, id));
    }

    @Transactional(readOnly = true)
    public boolean existePorConsultaId(Long consultaId) {
        if (consultaId == null || consultaId <= 0) {
            return false;
        }
        Long quantidade = entityManager.createQuery(
                        "SELECT COUNT(a) FROM AtendimentoEntity a WHERE a.consultaId = :consultaId", Long.class)
                .setParameter("consultaId", consultaId).getSingleResult();
        return quantidade > 0;
    }

    @Transactional(readOnly = true)
    public List<AtendimentoEntity> buscarPaginaPorProntuario(Long prontuarioId, int pagina, int tamanho) {
        validarPaginacao(prontuarioId, pagina, tamanho);
        return entityManager.createQuery(
                        "SELECT a FROM AtendimentoEntity a WHERE a.prontuarioId = :prontuarioId "
                                + "ORDER BY a.dataHora ASC, a.id ASC", AtendimentoEntity.class)
                .setParameter("prontuarioId", prontuarioId)
                .setFirstResult(Math.multiplyExact(pagina, tamanho))
                .setMaxResults(tamanho)
                .getResultList();
    }

    @Transactional(readOnly = true)
    public long contarPorProntuario(Long prontuarioId) {
        if (prontuarioId == null || prontuarioId <= 0) {
            throw new IllegalArgumentException("Prontuário inválido.");
        }
        return entityManager.createQuery(
                        "SELECT COUNT(a) FROM AtendimentoEntity a WHERE a.prontuarioId = :prontuarioId", Long.class)
                .setParameter("prontuarioId", prontuarioId).getSingleResult();
    }

    private void validarPaginacao(Long prontuarioId, int pagina, int tamanho) {
        if (prontuarioId == null || prontuarioId <= 0) {
            throw new IllegalArgumentException("Prontuário inválido.");
        }
        if (pagina < 0 || tamanho < 1 || tamanho > 100) {
            throw new IllegalArgumentException("Parâmetros de paginação inválidos.");
        }
    }
}

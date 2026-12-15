package br.edu.ifpa.saudecerta.prontuario.application;

import java.util.Optional;

/** Porta do Prontuário: não depende das classes nem do banco do agenda-service. */
public interface ConsultaPort {
    Optional<ConsultaResumo> buscarConsulta(Long consultaId);

    /** POST /api/consultas/{id}/realizacao; operação idempotente na Agenda. */
    void marcarRealizada(Long consultaId);
}

package br.edu.ifpa.saudecerta.prontuario.application;

import java.time.LocalDateTime;

/** Contrato HTTP definido pela issue #41; propriedade do consumidor (Prontuário). */
public record ConsultaResumo(Long id, Long pacienteId, Long profissionalId,
                             LocalDateTime dataHora, String status) {
}

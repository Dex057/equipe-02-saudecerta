-- Privilégios do usuário da aplicação no PostgreSQL (ADR-006, tabela "Tabelas, donos e privilégios").
-- Só roda no PostgreSQL. O Flyway conecta com o dono das tabelas; a aplicação usa o papel
-- saudecerta_app, criado pela operação antes da primeira migração.
-- age_disponibilidade entra aqui quando a tabela existir.
-- Alterada no PF para incluir seg_usuario: não há banco implantado com a versão anterior.

GRANT SELECT, INSERT, UPDATE ON cad_paciente, cad_profissional, cad_especialidade TO saudecerta_app;
GRANT SELECT, INSERT, DELETE ON cad_profissional_especialidade TO saudecerta_app;

GRANT SELECT, INSERT, UPDATE ON age_consulta TO saudecerta_app;

-- RN05: o prontuário é somente-anexação.
GRANT SELECT, INSERT ON pro_prontuario, pro_atendimento, pro_complemento,
    pro_prescricao, pro_item_prescricao TO saudecerta_app;
-- RF09: a solicitação de exame só muda de status.
GRANT SELECT, INSERT ON pro_solicitacao_exame TO saudecerta_app;
GRANT UPDATE (status) ON pro_solicitacao_exame TO saudecerta_app;

-- RF15: usuário é desativado, nunca apagado (a trilha de auditoria guarda o id).
GRANT SELECT, INSERT ON seg_usuario TO saudecerta_app;
GRANT UPDATE (ativo) ON seg_usuario TO saudecerta_app;

-- RF12: trilha de auditoria imutável.
GRANT SELECT, INSERT ON aud_registro_auditoria TO saudecerta_app;

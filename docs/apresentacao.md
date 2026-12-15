# SaúdeCerta — Roteiro da defesa (Projeto Final)

Cerca de 15 minutos: 10 de apresentação e 5 de demonstração. Cada um apresenta o que fez. Os detalhes estão nos documentos ligados; aqui fica só o fio da conversa.

## 1. Problema e drivers (Edson, 2 min)

- Clínica com agenda em planilha e prontuário em papel: dois pacientes no mesmo horário, e ninguém sabe quem leu o prontuário ([visão](visao.md)).
- Três drivers que brigam entre si ([requisitos](requisitos.md)): **auditar toda leitura** (RNF02), **responder rápido** (RNF03) e **não travar a recepção** com segurança (RNF01 × RNF06).

## 2. Arquitetura hoje (Marcus, 2 min)

- Diagrama de contêineres: monólito modular (Cadastro, Prontuário, Segurança e Auditoria), `agenda-service` e um PostgreSQL com um banco por serviço ([arquitetura](arquitetura.md)).
- Componentes do Prontuário: quem consome é dono da porta. A Agenda virou remota sem mudar a regra de negócio, só o adaptador ([ADR-003](adr/ADR-003-dominio-hexagonal.md)).

## 3. Decisões e o que cada uma custou (5 min)

| Decisão | Quem | Por que esta | O que custou |
|---|---|---|---|
| [ADR-001](adr/ADR-001-monolito-modular.md) Monólito modular | Edson | 3 pessoas e um semestre; as fronteiras já nascem prontas para extrair | Um processo só até o E3: um módulo com defeito derrubava todos |
| [ADR-002](adr/ADR-002-auditoria-hibrida.md) Auditoria híbrida | Edson | Leitura assíncrona, escrita e negativa síncronas: nenhuma alteração clínica sem rastro | Uma leitura pode perder o registro se o processo morrer de repente |
| [ADR-004](adr/ADR-004-rbac-jwt.md) Perfis, titularidade e JWT de 8 h | Vergílio | Um login por turno, sem sessão no servidor; o mesmo token vale nos dois serviços | Desativar um usuário não derruba o token já emitido |
| [ADR-005](adr/ADR-005-conflito-de-horario.md) Conflito de horário no banco | Vergílio | Validar só na aplicação deixa uma corrida; o `UNIQUE` fecha | Uma coluna a mais (`horario_ocupado`) e a tradução do erro em `409` |
| [ADR-006](adr/ADR-006-banco-por-modulo.md) Tabelas por módulo, sem FK entre módulos | Marcus | Foi o que permitiu mover `age_consulta` para outro banco | A integridade entre módulos fica por conta da aplicação |
| [ADR-007](adr/ADR-007-extracao-agenda.md) Extrair a Agenda, não o Prontuário | Edson | Agenda 46 × Prontuário 34: a extração não passa pelo dado clínico nem pela auditoria | Os serviços dependem um do outro; pode sobrar consulta REALIZADA sem atendimento |

## 4. Demonstração (5 min)

Antes da aula: `docker compose down -v && docker compose up -d --build`, esperar `docker compose ps` mostrar os três `healthy`, pôr a senha do admin em [`api.http`](api.http) e executar os passos 1 a 8 (cadastros e logins). Ao vivo:

| Passo | O que mostrar | O que dizer |
|---|---|---|
| 10 e 11 | Recepção marca; a segunda marcação dá `409` | O problema da planilha, resolvido no banco |
| 14 | Dr. Paulo atende no monólito e a consulta vira REALIZADA no outro serviço | Dois serviços, dois bancos, um token |
| 15 e 17 | Segundo atendimento dá `422`; `PUT` dá `405` | Prontuário só recebe registro novo |
| 20 | Paciente, outra médica e recepção recebem `403` | Perfil e titularidade |
| 21 | A trilha mostra quem leu, quem escreveu e quem foi barrado | O driver que originou o ADR-002 |
| 23 | `docker compose stop agenda`: atendimento dá `503`, o histórico continua | O que a extração isola e o que ela não isola |

Se algo falhar ao vivo, a tabela de resultados do [README](../README.md#demonstração) mostra a última execução completa.

## 5. Perguntas prováveis

- **Por que não microsserviços desde o começo?** Custo de operação para 20 profissionais e 3 desenvolvedores; o ADR-001 já previa a extração, e ela aconteceu.
- **Por que não extrair o Prontuário?** A auditoria de escrita está na mesma transação do atendimento. Separados, isso viraria chamada remota no caminho clínico ou exigiria outbox.
- **E se a Agenda responder e o monólito cair antes do commit?** A consulta fica REALIZADA sem atendimento. Refazer o registro funciona, porque `/realizacao` é idempotente. A garantia completa pediria saga ou outbox, demais para esta escala.
- **E se a Agenda cair?** Não se marca nem se registra atendimento (`503`); cadastro, login, histórico e auditoria continuam.
- **O que é reutilizado?** O `componentes/seguranca-jwt`: os dois serviços usam o mesmo código para validar o token.
- **O que a medição ensinou?** Com a fila de auditoria cheia, a leitura do prontuário falhava no PostgreSQL, e o H2 escondia isso. A correção está na nota do PF do ADR-002.
- **O que ficou de fora?** Front-end, relatórios (RF13), disponibilidade por profissional e rotas para criar prescrição e exame: ver [Pontos em aberto](arquitetura.md#6-pontos-em-aberto).

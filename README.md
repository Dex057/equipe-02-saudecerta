# SaúdeCerta — Sistema de Gestão de Clínica

Estudo de caso da disciplina TEADS0347 — Desenvolvimento de Aplicações Multicamadas (IFPA, turma NOITE C795NL, 2026.2, Prof. Márcio Goes do Nascimento).

Sistema web multicamadas para digitalizar o fluxo de atendimento de uma clínica de médio porte: cadastro de pacientes e profissionais, agenda de consultas, prontuário eletrônico, prescrição/exames e controle de acesso com auditoria.

## Equipe

| Integrante | Frente no E2 | ADRs sob responsabilidade | Revisa os PRs de |
|---|---|---|---|
| Edson Davi Farias Martins ([@Dex057](https://github.com/Dex057)) | Coordenação, auditoria, implantação e cenários de qualidade | ADR-001, ADR-002 | Vergílio |
| Marcus Carreira Júnior ([@MarcusCarreiraJr](https://github.com/MarcusCarreiraJr)) | Diagramas C4 (draw.io) e modelo de domínio | ADR-003, ADR-006 | Edson |
| Vergílio Junior ([@vergiliojunior123-png](https://github.com/vergiliojunior123-png)) | Contrato REST, segurança e rastreabilidade | ADR-004, ADR-005 | Marcus |

## Entregas

Cada entrega acrescenta ao repositório e é marcada com uma tag.

- [x] **E1** — Visão e Requisitos (tag [`E1`](../../tree/E1)): [`docs/visao.md`](docs/visao.md), [`docs/requisitos.md`](docs/requisitos.md)
- [x] **E2** — Projeto Arquitetural (tag [`E2`](../../tree/E2)): [`docs/arquitetura.md`](docs/arquitetura.md), [`docs/adr/`](docs/adr/README.md), [`docs/rastreabilidade.md`](docs/rastreabilidade.md)
- [x] **E3** — Protótipo em Spring Boot (tag [`E3`](../../tree/E3)): código em `src/`, demonstração em [`docs/api.http`](docs/api.http), diferenças em relação ao E2 nas notas dos ADRs e em [Pontos em aberto](docs/arquitetura.md#6-pontos-em-aberto)
- [ ] **Projeto Final** — Arquitetura baseada em serviços

## Cronograma do E2

| Até | Meta | Issues |
|---|---|---|
| Sáb 07/11 | Merge dos PRs de organização e de melhorias do E1; convites aceitos | PR #1, PR #2, #3 |
| Dom 08/11 | Decisões independentes prontas, com PR aberto | #4, #5, #7, #9, #10, #11, #12, #13 |
| Seg 09/11, manhã | Dependentes das anteriores | #6, #8 |
| Seg 09/11, noite | Matriz fechada e documentos lidos em sequência | #14, #15 (revisão) |
| Ter 10/11 | Merge, tag `E2` e link no AVA, antes do início da aula | #15 |

Se uma issue atrasar, avise na própria issue: a #14 só fecha depois das demais.

## Estrutura do repositório

```
docs/
  visao.md            visão, stakeholders, atores, escopo e estilo arquitetural (E1)
  requisitos.md       RF, RNF, RN, casos de uso e drivers (E1)
  arquitetura.md      C4, camadas, modelo de domínio e cenários de qualidade (E2)
  arquitetura.drawio  diagramas C4 editáveis (E2)
  img/                imagens exportadas do draw.io (E2)
  adr/                uma decisão arquitetural por arquivo (E2)
  rastreabilidade.md  matriz requisito → decisão → componente → teste (E2)
  api.http            demonstração da API, passo a passo (E3)
ref/                  material do professor
src/                  código Spring Boot (a partir do E3)
```

## Como trabalhamos

As tarefas ficam no [quadro do E2](https://github.com/users/Dex057/projects/2/views/2): Bloqueada → A fazer → Em andamento → Em revisão → Concluída. Para ver só as suas, filtre por `label:resp:seunome`.

1. Pegue uma issue sua e mova para "Em andamento". Cada issue diz o que fazer, em que branch e quando está pronta.
2. Crie a branch a partir da principal: `git checkout -b e2-nome-da-tarefa`.
3. Faça commits pequenos, com mensagem clara: `E2: adiciona alternativas ao ADR-004`.
4. Abra um Pull Request com `Closes #N` na descrição e peça revisão a quem revisa você (tabela acima). Mova a issue para "Em revisão".
5. Só entra na branch principal depois de revisado. No fim da entrega: `git tag E2 && git push --tags`.

Nunca suba senha, chave ou `target/`. Dúvidas sobre a tarefa ficam na própria issue.

## E3: como executar

Requisitos: **JDK 17** (o projeto traz o Maven Wrapper, não precisa instalar o Maven). Docker é opcional: só o `PrivilegiosPostgresTest` usa, e ele é pulado quando o Docker não está rodando.

```
./mvnw -f componentes/seguranca-jwt/pom.xml install   # uma vez, e de novo quando o componente mudar
./mvnw test              # roda todos os testes (no Windows: mvnw.cmd test)

export SAUDECERTA_JWT_SEGREDO=$(openssl rand -hex 32)   # obrigatório para subir; os testes já têm o deles
export SAUDECERTA_ADMIN_SENHA=uma-senha-sua              # cria o usuário "admin" na primeira subida
./mvnw spring-boot:run   # sobe a API em http://localhost:8080
```

O `componentes/seguranca-jwt` é o componente reutilizável que emite e valida o JWT (ADR-004); o monólito e o `agenda-service` dependem dele. Sem `SAUDECERTA_JWT_SEGREDO` (32 bytes ou mais) a API não sobe, de propósito.

Login: `POST /api/auth/login` com `{"login": "admin", "senha": "..."}` devolve o token; mande-o em `Authorization: Bearer <token>`. O admin cria os outros usuários em `POST /api/usuarios` (perfil `RECEPCAO`, `PROFISSIONAL`, `PACIENTE` ou `ADMIN`; profissional e paciente com `vinculoId`). Nos testes, `ComoUsuario.como(Perfil.PROFISSIONAL, 17L)` faz a requisição como um usuário autenticado, sem precisar de login.

### Com Docker Compose (PostgreSQL, como em produção)

```
cp .env.exemplo .env        # e troque todos os valores
docker compose up -d --build
docker compose ps           # api, agenda e db "healthy"
```

O monólito fica em http://localhost:8080 e o `agenda-service` em http://localhost:8081 (o banco não é exposto). O Flyway migra com o dono das tabelas, e a aplicação conecta com o papel `saudecerta_app`, que não pode alterar nem apagar registro clínico (ADR-006). Para zerar os dados: `docker compose down -v`.

### Demonstração

[`docs/api.http`](docs/api.http) tem o fluxo completo, na ordem: cadastro, agenda, atendimento, prontuário e auditoria. Abra no VS Code com a extensão REST Client (`humao.rest-client`) e clique em "Send Request" em cada bloco, de cima para baixo; os ids de um passo são usados nos seguintes. Como o banco é em memória, reiniciar a API zera os dados.

Resultado de uma execução do arquivo contra a API (01/12/2026):

| Passo | Requisição | Resposta |
|---|---|---|
| 1–2 | Especialidade e paciente | `201` |
| 3 | Paciente com CPF repetido | `409` (RN01) |
| 4 | Busca por prefixo do nome | `200`, paginada |
| 5–6 | Profissional e horários livres do dia | `201`, `200` |
| 7 | Marca consulta | `201`, AGENDADA |
| 8 | Mesmo profissional e horário | `409` (RN02) |
| 9 | Horário fora da grade | `422` |
| 10 | Remarca e cancela outra consulta | `201`, `200`, `200` CANCELADA |
| 11 | Registra o atendimento | `201`; a consulta passa a REALIZADA |
| 12 | Segundo atendimento da mesma consulta | `422` |
| 13 | `PUT` no atendimento | `405`, `Allow: POST` (RN05) |
| 14 | Complemento do atendimento | `201` |
| 15 | Histórico do prontuário | `200`, atendimento com o complemento |
| 16 | Trilha de auditoria do paciente | `200`: duas escritas e a leitura do passo 15 |
| 17 | Rota inexistente e id inválido | `404`, `400` |

O que o protótipo deixou de fora (login e JWT, disponibilidade por profissional, criação de prescrição e exame pela API, relatórios) está em [Pontos em aberto](docs/arquitetura.md#6-pontos-em-aberto).

O banco de desenvolvimento é o H2 em memória, em modo PostgreSQL. O esquema vem das migrações em `src/main/resources/db/migration` (Flyway); o Hibernate só confere se as entidades batem (`ddl-auto: validate`).

### Como trabalhamos no E3

- **Cada pessoa é dona de um módulo** e só edita o próprio pacote em `src/main/java/br/edu/ifpa/saudecerta/`: Edson (`cadastro`, `seguranca.auditoria`), Vergílio (`agenda`), Marcus (`prontuario`). Mexer em `shared/`, `pom.xml` ou `application.yml` é um PR pequeno e à parte.
- **Um módulo só fala com outro pela interface pública** (`CadastroApi`, `AgendaApi` e os `*Resumo`, na raiz do pacote do módulo). O `ArquiteturaTest` quebra o build se alguém acessar `api`, `application`, `domain` ou `infra` de outro módulo, ou se o `domain` importar JPA ou Spring.
- **Migrações por faixa de versão**, para as branches não colidirem: cadastro V10–V19, agenda V20–V29, prontuário V30–V39, segurança V40–V49, auditoria V50–V59. Tabelas com o prefixo do módulo (`cad_`, `age_`, `pro_`, `seg_`, `aud_`), como no ADR-006.
- **Erros** seguem o envelope `{codigo, mensagem, timestamp}` e os status do `arquitetura.md` (400, 404, 409, 422). Lance `RecursoNaoEncontradoException`, `ConflitoException` ou `RegraDeNegocioException`; o `GlobalExceptionHandler` converte.
- **"Hoje" vem do `Clock` injetado**, nunca de `LocalDate.now()`, para o teste poder fixar a data (RN03).
- Branch `e3-<tarefa>`, PR com `Closes #N`, revisão por quem a tabela da equipe indica, em até 12 horas. Todo PR roda `./mvnw test` antes de ser aberto.

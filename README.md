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
- [x] **Projeto Final** — Arquitetura baseada em serviços (tag [`PF`](../../tree/PF)): `agenda-service` extraído do monólito ([ADR-007](docs/adr/ADR-007-extracao-agenda.md)), componente `seguranca-jwt`, login e perfis, Docker Compose. Roteiro da defesa em [`docs/apresentacao.md`](docs/apresentacao.md); situação de cada requisito e medições na [matriz](docs/rastreabilidade.md#situação-no-projeto-final)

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
  visao.md              visão, stakeholders, atores, escopo e estilo arquitetural (E1)
  requisitos.md         RF, RNF, RN, casos de uso e drivers (E1)
  arquitetura.md        C4, camadas, modelo de domínio e cenários de qualidade (E2, revisto no PF)
  arquitetura.drawio    diagramas C4 editáveis
  img/                  imagens exportadas do draw.io
  adr/                  uma decisão arquitetural por arquivo
  rastreabilidade.md    matriz requisito → decisão → componente → teste, situação e medições
  api.http              demonstração dos dois serviços, passo a passo
  apresentacao.md       roteiro da defesa (PF)
src/                    monólito: Cadastro, Prontuário, Segurança e Auditoria (porta 8080)
servicos/agenda/        agenda-service, com API e banco próprios (porta 8081)
componentes/seguranca-jwt/  emissão e validação do JWT, usado pelos dois serviços
docker-compose.yml      PostgreSQL, monólito e agenda-service
ref/                    material do professor
```

## Como trabalhamos

As tarefas ficam no [quadro do projeto](https://github.com/users/Dex057/projects/2/views/2): Bloqueada → A fazer → Em andamento → Em revisão → Concluída. Para ver só as suas, filtre por `label:resp:seunome`.

1. Pegue uma issue sua e mova para "Em andamento". Cada issue diz o que fazer, em que branch e quando está pronta.
2. Crie a branch a partir da principal: `git checkout -b e2-nome-da-tarefa`.
3. Faça commits pequenos, com mensagem clara: `E2: adiciona alternativas ao ADR-004`.
4. Abra um Pull Request com `Closes #N` na descrição e peça revisão a quem revisa você (tabela acima). Mova a issue para "Em revisão".
5. Só entra na branch principal depois de revisado. No fim da entrega: `git tag E2 && git push --tags`.

Nunca suba senha, chave ou `target/`. Dúvidas sobre a tarefa ficam na própria issue.

## Como executar

### Com Docker Compose (os dois serviços e o PostgreSQL)

```
cp .env.exemplo .env          # e troque todos os valores
docker compose up -d --build
docker compose ps             # api, agenda e db "healthy"
```

O monólito fica em http://localhost:8080 e o `agenda-service` em http://localhost:8081. O banco não é exposto. O Flyway migra o banco do monólito com o dono das tabelas, e a aplicação conecta com o papel `saudecerta_app`, que não pode alterar nem apagar registro clínico (ADR-006). Para zerar os dados: `docker compose down -v`.

### Sem Docker (H2 em memória)

Requisito: **JDK 17** (o projeto traz o Maven Wrapper). No Windows, use `mvnw.cmd`, e o Git Bash para os `export`.

```
./mvnw -f componentes/seguranca-jwt/pom.xml install      # uma vez, e de novo quando o componente mudar

export SAUDECERTA_JWT_SEGREDO=$(openssl rand -hex 32)    # o mesmo valor nos dois terminais
export SAUDECERTA_ADMIN_SENHA=uma-senha-sua              # cria o usuário "admin" na primeira subida
./mvnw spring-boot:run                                   # monólito, porta 8080
./mvnw -f servicos/agenda/pom.xml spring-boot:run        # em outro terminal: agenda-service, porta 8081
```

Sem `SAUDECERTA_JWT_SEGREDO` (32 bytes ou mais) os serviços não sobem, de propósito. Reiniciar zera os dados. O esquema vem das migrações do Flyway em cada projeto; o Hibernate só confere se as entidades batem (`ddl-auto: validate`).

### Testes

```
./mvnw -f componentes/seguranca-jwt/pom.xml install      # componente
./mvnw test                                              # monólito
./mvnw -f servicos/agenda/pom.xml test                   # agenda-service
```

Os segredos de teste já estão nos projetos. Só o `PrivilegiosPostgresTest` usa o Docker; com ele desligado, o teste é pulado. Para testar uma rota como um usuário autenticado, sem login: `ComoUsuario.como(Perfil.PROFISSIONAL, 17L)`.

### Login

`POST /api/auth/login` com `{"login": "admin", "senha": "..."}` devolve o token, que vale nos dois serviços: mande-o em `Authorization: Bearer <token>`. O admin cria os outros usuários em `POST /api/usuarios` (perfil `RECEPCAO`, `PROFISSIONAL`, `PACIENTE` ou `ADMIN`; profissional e paciente com `vinculoId`).

### Demonstração

[`docs/api.http`](docs/api.http) tem o fluxo completo, na ordem. Abra no VS Code com a extensão REST Client (`humao.rest-client`), preencha `@senhaAdmin` e clique em "Send Request" em cada bloco, de cima para baixo; os ids e tokens de um passo são usados nos seguintes. Cada bloco traz o status esperado.

Resultado da execução contra o Docker Compose (15/12/2026):

| Passo | Requisição | Resposta |
|---|---|---|
| 0–2 | Saúde dos serviços, login do admin, especialidade | `200`, `200`, `201` |
| 3–5 | Paciente, CPF repetido, busca por nome | `201`, `409` (RN01), `200` |
| 6–8 | Dois profissionais, um usuário por perfil, logins | `201`, `201`, `200` |
| 9 | Recepção vê os horários livres na Agenda | `200` |
| 10–12 | Marca; mesmo horário; fora da grade | `201`, `409` (RN02), `422` |
| 13 | Marca, remarca e cancela outra consulta | `201`, `200`, `200` (RN07) |
| 14–15 | Atendimento no monólito; segundo atendimento | `201`, a consulta passa a REALIZADA; `422` |
| 16 | Atendimento de consulta futura | `422` (RN03) |
| 17–18 | `PUT` no atendimento; complemento | `405` (RN05), `201` |
| 19 | Profissional abre o histórico | `200` |
| 20 | Sem token; paciente marcando; consultas próprias; consulta de outra profissional; recepção no prontuário e na auditoria | `401`, `403`, `200`, `403`, `403` (pendente: #44), `403` (RN06) |
| 21 | Trilha de auditoria: escritas, leitura e negativas | `200` |
| 22 | Desativar o último administrador | `422` |
| 23 | Atendimento com a Agenda parada; histórico | `503`, `200` |

O que ficou de fora (front-end, disponibilidade por profissional, criação de prescrição e exame pela API, relatórios) está em [Pontos em aberto](docs/arquitetura.md#6-pontos-em-aberto).

### Convenções do código

- **Cada pessoa é dona de um módulo** e só edita o próprio pacote em `src/main/java/br/edu/ifpa/saudecerta/`: Edson (`cadastro`, `seguranca`), Marcus (`prontuario`); Vergílio é dono de `servicos/agenda/`. Mexer em `shared/`, `pom.xml` ou `application.yml` é um PR pequeno e à parte.
- **Um módulo só fala com outro pela interface pública** (`CadastroApi` e os `*Resumo`, na raiz do pacote do módulo), e com o `agenda-service` só pela porta `ConsultaPort` do Prontuário. O `ArquiteturaTest` quebra o build se alguém acessar `api`, `application`, `domain` ou `infra` de outro módulo, ou se o `domain` importar JPA ou Spring.
- **Migrações por faixa de versão**, para as branches não colidirem: cadastro V10–V19, agenda V20–V29 (até o E3), prontuário V30–V39, segurança V40–V49, auditoria V50–V59. Tabelas com o prefixo do módulo (`cad_`, `age_`, `pro_`, `seg_`, `aud_`), como no ADR-006.
- **Erros** seguem o envelope `{codigo, mensagem, timestamp}` e os status do `arquitetura.md` (400, 401, 403, 404, 409, 422, 503). Lance `RecursoNaoEncontradoException`, `ConflitoException` ou `RegraDeNegocioException`; o `GlobalExceptionHandler` converte.
- **"Hoje" vem do `Clock` injetado**, nunca de `LocalDate.now()`, para o teste poder fixar a data (RN03).
- Branch `pf-<tarefa>` (no E3, `e3-<tarefa>`), PR com `Closes #N`, revisão por quem a tabela da equipe indica, em até 12 horas. Todo PR roda `./mvnw test` antes de ser aberto.

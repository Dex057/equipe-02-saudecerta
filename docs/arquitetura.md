# SaúdeCerta — Projeto Arquitetural (E2, atualizado para o Projeto Final)

**Disciplina:** TEADS0347 — Desenvolvimento de Aplicações Multicamadas
**Turma:** NOITE C795NL
**Docente:** Márcio Goes do Nascimento
**Período:** 2026.2
**Entrega:** E2 — Projeto Arquitetural, com atualização da arquitetura do PF

**Equipe:**
| Nome completo |
|---|
| Edson Davi Farias Martins |
| Marcus Carreira Júnior |
| Vergílio Junior |

**Repositório Git:** `https://github.com/Dex057/equipe-02-saudecerta`

---

## 1. Introdução e premissas

Este documento transforma os requisitos da E1 ([`visao.md`](visao.md) e [`requisitos.md`](requisitos.md)) em arquitetura. Ele contém: diagramas C4 (seção 2, fonte editável em `arquitetura.drawio`), camadas e componentes (seção 3), modelo de domínio (seção 4) e cenários de qualidade (seção 5). As decisões estão em [`adr/`](adr/README.md) e a matriz de rastreabilidade em [`rastreabilidade.md`](rastreabilidade.md).

A E1 deixou como ponto central a tensão entre **segurança/auditoria** (RNF01, RNF02, RNF07) e **desempenho/usabilidade** (RNF03, RNF06). Todas as decisões abaixo foram tomadas olhando para essa tensão, e cada ADR diz qual lado ela favorece e o que custa.

**Premissas assumidas pela equipe** (não vêm do guia do caso; estão aqui para ficarem explícitas e poderem ser contestadas):

- **P1 — Front-end.** A disciplina avalia a arquitetura e a API (E3). A aplicação web (SPA) aparece nos diagramas como contêiner, mas sua tecnologia não está definida e ela não é entregue no protótipo; a API será exercitada por Postman/Insomnia.
- **P2 — Volume de referência.** Para dimensionar os cenários de desempenho, assumimos até 50 mil pacientes e 500 mil consultas na base. É uma premissa a ser validada com dados sintéticos no E3.
- **P3 — Horários de duração fixa.** A agenda de um profissional é dividida em horários de duração fixa (por exemplo, 30 min), gerados a partir da disponibilidade (RF03). Assim, "mesmo horário" (RN02) significa "mesma data/hora de início".
- **P4 — Implantação no PF.** Uma API monolítica e um `agenda-service` no mesmo host; um contêiner PostgreSQL com dois bancos lógicos, sem réplica nem failover.
- **P5 — Convenção de nomes.** Pacotes em `br.edu.ifpa.saudecerta.<modulo>.{api,application,domain,infra}`; os projetos do monólito e `servicos/agenda/` são separados, com a biblioteca `componentes/seguranca-jwt/` reutilizada.

---

## 2. Diagramas C4

### 2.1 Nível 1 — Contexto do sistema

Mostra o SaúdeCerta como uma caixa preta, quem o usa e o que está ao redor. Os sistemas externos tracejados **não existem hoje**: são as extensões futuras listadas como fora do escopo no guia (faturamento/convênios, laboratórios, assinatura ICP-Brasil). Ficam no diagrama para mostrar onde o sistema vai crescer (RNF05).

![C4 nível 1 — Contexto do SaúdeCerta](img/c4-1-contexto.png)
*Fonte editável: [arquitetura.drawio](arquitetura.drawio), página 1.*

### 2.2 Nível 2 — Contêineres (Projeto Final)

O Projeto Final segue a decisão [ADR-007](adr/ADR-007-extracao-agenda.md): **a Agenda é um serviço Spring Boot independente**, enquanto Cadastro, Prontuário, Segurança e Auditoria permanecem na **API monolítica modular**. Os clientes de demonstração (REST Client/Postman) acessam cada API diretamente; não há gateway nem SPA implementada. As portas **8080** (API) e **8081** (Agenda) estão publicadas pelo Compose usando HTTP local; HTTPS exigiria um proxy/TLS adicional.

![C4 nível 2 — Contêineres do Projeto Final](img/c4-2-conteineres.png)

*Fonte editável: [`arquitetura.drawio`](arquitetura.drawio), aba "2 - Contêineres (PF)".*

| Unidade C4 | Implantação / responsabilidade | Comunicação e persistência |
|---|---|---|
| **API monólito** (`api:8080`) | Spring Boot; Cadastro, Prontuário, Segurança (login/JWT) e Auditoria | REST para `agenda-service`, JPA no banco lógico `saudecerta` |
| **Agenda** (`agenda:8081`) | Spring Boot em `servicos/agenda/`; consulta, grade, regras de conflito e realização | REST para Cadastro, JPA no banco lógico `agenda` |
| **seguranca-jwt** | Componente Java **reutilizável** em `componentes/seguranca-jwt/` | Biblioteca incluída no build das duas APIs; **não** é serviço em execução |
| **PostgreSQL** (`db:5432`) | **Um** contêiner Docker com volume `dados` | **Dois bancos lógicos**, `saudecerta` e `agenda`, e usuários de aplicação distintos (`saudecerta_app` e `agenda_app`) |
| **Cliente / SPA** | REST Client ou Postman no PF; SPA apenas prevista na E2 | Requisições HTTP autenticadas com Bearer JWT |

**Fluxos REST:** o Prontuário consulta `GET /api/consultas/{id}` e finaliza por `POST /api/consultas/{id}/realizacao` na Agenda; a Agenda valida referências chamando `GET /api/pacientes/{id}` e `GET /api/profissionais/{id}` na API. O cabeçalho `Authorization` do solicitante é repassado nessas chamadas (ADR-007). A segurança JWT por perfil e titularidade da Agenda está integrada à `main` pela #42 (PR #54). A autorização clínica do Prontuário (#44) e a remoção das rotas legadas da Agenda do monólito (#41) permanecem pendentes; o desenho identifica o estado-alvo dessas duas mudanças.

### 2.3 Nível 3 — Componentes da API e do serviço Agenda

O sistema mantém camadas `api / application / domain / infra`, mas em **dois processos separados**. `CadastroApi` é a porta pública do módulo Cadastro dentro do monólito; a Agenda remota utiliza sua própria porta `CadastroPort`, implementada por `CadastroRestClient`. O Prontuário utiliza `ConsultaPort`, implementada por `AgendaRestAdapter`, para não depender de classes internas do `agenda-service`. Auditoria continua no monólito, acionada por `shared.eventos` (ADR-002 e ADR-007).

#### 2.3.1 Visão geral dos módulos e das fronteiras

![C4 nível 3 — Componentes e fronteiras do PF](img/c4-3-componentes-visao-geral.png)

*Fonte editável: [`arquitetura.drawio`](arquitetura.drawio), aba "3 - Componentes (PF)".*

| Componente | Processo / código | Situação no PF |
|---|---|---|
| **Cadastro** | Monólito: `cadastro.api`, `cadastro.application`, `cadastro.domain`, `cadastro.infra` | CRUD de paciente, profissional e especialidade; leituras para a Agenda |
| **Prontuário** | Monólito: `prontuario.*` | Atendimento, complemento, histórico e status de exame; integra Agenda por REST |
| **Segurança** | Monólito: `seguranca.*`; biblioteca `componentes/seguranca-jwt/` | Emissão de token, autenticação e perfis; módulo compartilhado de JWT |
| **Auditoria** | Monólito: `seguranca.auditoria.*` | `AuditoriaListener` registra leitura, escrita e acesso negado |
| **Agenda** | `servicos/agenda/` | API e JPA próprios; valida paciente/profissional via REST no monólito |
| **Relatórios** | Pacote-base `relatorios`, sem implementação de RF13 | **Pendente** — não apresentar como endpoint existente |
| **shared.eventos** | Monólito: `shared.eventos` | Contratos de eventos; não é um serviço de mensageria independente |

**Importante:** o desenho da E2 continha Agenda no mesmo processo e consultas SQL de Relatórios sobre `age_consulta`. No PF, Relatórios não está implementado; quando surgir, dados da Agenda deverão vir da API do serviço ou de uma integração planejada, não de SQL cruzando bancos (ADR-007).

#### 2.3.2 Zoom: Prontuário, autorização e integração com a Agenda

![C4 nível 3 — Componentes do Prontuário no PF](img/c4-4-componentes-prontuario.png)

*Fonte editável: [`arquitetura.drawio`](arquitetura.drawio), aba "4 - Componentes: Prontuário (PF)".*

As quatro classes de entrada HTTP são `ProntuarioAtendimentoController`, `ProntuarioComplementoController`, `ProntuarioExameController` e `ProntuarioHistoricoController`. Elas delegam, respectivamente, a `RegistrarAtendimentoFacade`, `ComplementarAtendimentoService`, `AlterarStatusExameService` e `ConsultarHistoricoCompletoService`. Para o registro de atendimento, o fluxo transacional usa `RegistrarAtendimentoService` e, **por último**, chama `ConsultaPort.marcarRealizada`; uma falha na chamada desfaz a transação local, conforme ADR-007. Resta o risco documentado de falha de commit local **após** sucesso remoto.

`ConsultaPort` e `ConsultaResumo` são contratos do **consumidor**, definidos em `prontuario.application`. O adaptador `prontuario.infra.AgendaRestAdapter` utiliza `RestClient` configurado com timeout de 2 segundos, repassa o token Bearer e trata respostas HTTP (404/422/503). Não há dependência Java direta de `prontuario` sobre as classes de domínio da Agenda.

A issue #44 substitui `AutorizacaoProntuarioPorHeader` por `AutorizacaoProntuarioPorToken` com `UsuarioAutenticado.atual()`. As decisões clínicas obedecem RN06: RECEPCAO e ADMIN não acessam conteúdo clínico; PACIENTE só lê o próprio prontuário (`vinculoId = pacienteId`); PROFISSIONAL pode ler e alterar o status de exame; o registro e o complemento de atendimento ficam restritos ao profissional da consulta no estado-alvo da #44 (PR #55, ainda em revisão). `AccessDeniedException` vira `403` com evento `AcessoNegado`. Os eventos `ProntuarioAcessado`, `AtendimentoRegistrado` e `StatusExameAlterado` são enviados à auditoria com o `usuarioId` autenticado. A implementação da #44 entra na `main` após aprovação do PR #55.

#### 2.3.3 Zoom: Agenda extraída e consistência da realização

![C4 nível 3 — Componentes do agenda-service](img/c4-5-componentes-agenda.png)

*Fonte editável: [`arquitetura.drawio`](arquitetura.drawio), aba "5 - Componentes: Agenda (PF)".*

O `agenda-service` possui `AgendaController` (`agenda.api`), `AgendaService` (`agenda.application`), `Consulta` e os validadores de disponibilidade/conflito (`agenda.domain`) e `ConsultaJpaAdapter` (`agenda.infra`). `CadastroPort` declara as leituras externas; `CadastroRestClient` as implementa com `RestClient`, enviando o Authorization recebido na API. A restrição de banco sobre `age_consulta` é a barreira final contra dois agendamentos no mesmo slot (ADR-005).

`POST /api/consultas/{id}/realizacao` é **idempotente** para uma consulta já realizada. A verificação de duplicidade de atendimento ocorre no Prontuário, não na Agenda. A extração mantém dois sentidos de comunicação REST, com falhas de indisponibilidade traduzidas para 503 em vez de expor erro interno. As regras JWT/RBAC da Agenda e as verificações de titularidade foram integradas pela issue #42 / PR #54. O filtro exige token nas rotas de consulta, restringe marcação e atualização a RECEPCAO/ADMIN, realização ao PROFISSIONAL titular e horários livres a PROFISSIONAL/RECEPCAO/ADMIN. O controller restringe a leitura de consultas por PROFISSIONAL e PACIENTE aos respectivos vínculos.

#### 2.3.4 Componentes reais e rastreabilidade

Os nomes abaixo correspondem às classes efetivamente presentes em `src/`, `servicos/agenda/` ou à integração da issue #44, substituindo nomes conceituais da E2 que não correspondiam a classes concretas.

| Componente | Local | Responsabilidade |
|---|---|---|
| `PacienteController`, `ProfissionalController`, `EspecialidadeController` | `cadastro.api` | Rotas REST do Cadastro; `/api/profissionais/{id}` foi acrescentada pelo PR #48 |
| `PacienteService`, `ProfissionalService`, `EspecialidadeService` | `cadastro.application` | Casos de uso e validação de dados |
| `AuthController`, `UsuarioController`, `SegurancaConfig` | `seguranca` | Login, usuários, perfis e segurança HTTP do monólito |
| `NegativaDeAcesso` | `seguranca.infra` | `401/403`, publicação de acesso negado |
| `ProntuarioAtendimentoController`, `ProntuarioHistoricoController` | `prontuario.api` | Escrita clínica e consulta ao histórico |
| `ProntuarioComplementoController`, `ProntuarioExameController` | `prontuario.api` | Complemento e mudança de status de exame |
| `AutorizacaoProntuarioPorToken` | `prontuario.application` (#44) | Perfis e titularidade pelo JWT, sem header forjável |
| `ConsultaPort` / `AgendaRestAdapter` | `prontuario.application` / `prontuario.infra` | Comunicação REST do Prontuário para a Agenda |
| `AuditoriaListener`, `AuditoriaService`, `AuditoriaController` | `seguranca.auditoria` | Registro e consulta da trilha |
| `AgendaController` / `AgendaService` | `servicos/agenda/` | Operações REST e regras de agendamento |
| `CadastroPort` / `CadastroRestClient` | `servicos/agenda/` | Leituras REST de pacientes e profissionais |
| `ConsultaJpaAdapter` / `ConsultaJpaRepository` | `servicos/agenda/` | Persistência exclusiva da Agenda |
| `SegurancaJwt`, `UsuarioAutenticado`, `Perfil` | `componentes/seguranca-jwt/` | Biblioteca compartilhada de autenticação e perfis |

### 2.4 Implantação — Docker Compose e limites de disponibilidade

*Camadas* são divisões lógicas do código; *tiers* são implantações físicas. O PF utiliza dois projetos Spring Boot, ambos organizados em camadas, implantados no mesmo servidor com **um PostgreSQL** e bancos lógicos separados.

| Contêiner Compose | Porta | Dados / configuração | Disponibilidade |
|---|---|---|---|
| `api` | `8080:8080` | Monólito; `SPRING_DATASOURCE_URL=jdbc:postgresql://db:5432/saudecerta`; usuário `saudecerta_app`; segredo JWT por ambiente | `depends_on: db service_healthy`, healthcheck `/actuator/health`, `restart: unless-stopped` |
| `agenda` | `8081:8081` | Serviço extraído; `jdbc:postgresql://db:5432/agenda`; usuário `agenda_app`; mesmo segredo JWT | `depends_on: db service_healthy`, healthcheck próprio, `restart: unless-stopped` |
| `db` | Somente rede interna do Compose | `postgres:16-alpine`, bancos `saudecerta` e `agenda`, init `docker/postgres/init.sh`, volume `dados` | Healthcheck `pg_isready`, `restart: unless-stopped` |

A biblioteca `componentes/seguranca-jwt` é instalada com Maven antes de compilar os dois projetos; **não** aparece como serviço do Compose. A API do monólito usa `SAUDECERTA_AGENDA_URL=http://agenda:8081` e a Agenda usa `SAUDECERTA_CADASTRO_URL=http://api:8080`. Os dois serviços usam o mesmo `SAUDECERTA_JWT_SEGREDO`. As senhas de banco e de administrador são definidas em `.env` (referência em `.env.exemplo`) e não são versionadas.

**Limite arquitetural:** existe um único host e um único processo PostgreSQL, logo não há alta disponibilidade física. Healthchecks detectam indisponibilidade, mas o Docker Compose não reinicia automaticamente um processo apenas por ficar `unhealthy`; o `restart` cobre principalmente encerramentos do processo. Serviços dependem de chamadas REST e podem devolver `503` quando o vizinho está indisponível. A meta de RNF04 de 99% em expediente continua **meta de projeto**, não disponibilidade comprovada por este documento.

**Operação planejada, não automatizada pelo Compose:** backup `pg_dump` de ambos os bancos, retenção, restauração ensaiada, monitoramento de unhealthy e TLS na borda. Não considerar essas medidas implementadas até serem efetivamente configuradas e verificadas. O desligamento ordenado usa `stop_grace_period: 30s` e shutdown gracioso do Spring Boot.

## 3. Camadas e componentes

### 3.1 Camadas

Cada módulo repete as mesmas camadas (arquitetura hexagonal sobre monólito modular, conforme a E1). A **regra de dependência** é que tudo aponta para o domínio: `api → application → domain ← infra`.

| Camada | Pacote | Responsabilidade | Tecnologia (Spring) | Pode depender de |
|---|---|---|---|---|
| Apresentação | `<módulo>.api` | Expor REST, traduzir HTTP ↔ DTO, validar entrada e mapear exceções para status HTTP | `@RestController`, DTOs (records), Bean Validation, `@ControllerAdvice` | `application` |
| Aplicação | `<módulo>.application` | Orquestrar casos de uso, transações, autorização por caso de uso, publicar eventos | `@Service`, `@Transactional`, `@PreAuthorize` | `domain`, `*Api` de outros módulos |
| Domínio | `<módulo>.domain` | Entidades, objetos de valor, regras RN01–RN07, portas (interfaces) | Java puro, **sem** Spring Data/JPA | nada (só `shared`) |
| Persistência | `<módulo>.infra` | Adaptadores que implementam as portas; entidades JPA e mapeadores | `@Repository`, Spring Data JPA | `domain` |
| Transversal | `seguranca`, `shared` | Autenticação, RBAC, auditoria, eventos, tratamento de erros | Spring Security, `@ControllerAdvice`, `ApplicationEventPublisher` | — |

**Regras de dependência verificáveis** (viram testes ArchUnit no E3, ver ADR-001 e ADR-003):

1. `domain` não importa `jakarta.persistence`, `org.springframework.data` nem `org.springframework.web`.
2. `api` não acessa `infra` nem `domain` diretamente (só `application`).
3. Um módulo só usa de outro módulo os tipos `*Api` e seus DTOs `*Resumo`. Exceção documentada: `relatorios` lê tabelas de outros módulos apenas para consulta (ADR-006).
4. Não há ciclos entre módulos. Dependências de código: `prontuario → agenda → cadastro` e `agenda → cadastro`, via interfaces públicas. `relatorios` acessa apenas as tabelas autorizadas por SQL de leitura dedicado, conforme a exceção do ADR-006.

### 3.2 Estrutura de pacotes no Projeto Final

As classes Java seguem as camadas da seção 3.1. A separação física por projeto Maven (dois executáveis Spring Boot e uma biblioteca compartilhada) é:

```text
src/main/java/br/edu/ifpa/saudecerta/
  cadastro/              api, application, domain, infra
  prontuario/            api, application, domain, infra
  seguranca/             api, application, domain, infra
    auditoria/           api, application, domain, infra
  relatorios/            pacote-base (RF13 ainda não implementado)
  shared/                eventos, excecoes, configuracoes

servicos/agenda/src/main/java/br/edu/ifpa/saudecerta/
  agenda/                api, application, domain, infra
  config/                configuração do serviço (inclusive JWT, #42 concluída)
  shared/                tratamento local de excecoes

componentes/seguranca-jwt/src/main/java/br/edu/ifpa/saudecerta/
  componentes/jwt/       Perfil, UsuarioAutenticado, SegurancaJwt
```

O módulo legado `agenda/` pode continuar transitoriamente em `src/` até a limpeza prevista na issue #41, mas o projeto **extraído** reside em `servicos/agenda/` e possui banco e API próprios. Em tempo de execução, os serviços se comunicam por **HTTP/REST**, não por imports de camadas internas.

### 3.3 Controle de acesso por perfil (RBAC)

O monólito emite JWT por `POST /api/auth/login` e valida acesso com `SegurancaConfig`, `UsuarioAutenticado` e `NegativaDeAcesso`. A biblioteca reutilizável `seguranca-jwt` também serve ao `agenda-service` (a política de rotas e titularidade da Agenda foi integrada pela #42 / PR #54). A autorização clínica com `AutorizacaoProntuarioPorToken` e a titularidade RN06 fazem parte da #44. O código usa perfis `RECEPCAO`, `PROFISSIONAL`, `PACIENTE` e `ADMIN`.

| Recurso | RECEPCAO | PROFISSIONAL | PACIENTE | ADMIN |
|---|---|---|---|---|
| Cadastro de pacientes | criar, alterar, ler | ler | ler o próprio | criar, alterar, ler |
| Profissionais/especialidades | ler | ler | — | criar, alterar, ler |
| Agenda (consultas) | marcar, remarcar, cancelar, ler | ler as próprias e realizar as próprias | ler apenas as próprias | marcar, remarcar, cancelar, ler |
| **Conteúdo clínico** | **negado** | ler / status; registro e complemento só na consulta própria (alvo #44) | ler somente o próprio | **negado** |
| Auditoria | — | — | — | ler |
| Usuários e perfis | — | — | — | criar, listar, ativar/desativar |
| Relatórios RF13 | — | — | — | **não implementado** |

Não há rota `PUT /api/usuarios/{id}`: perfil e vínculo são imutáveis; só existe `PATCH /api/usuarios/{id}/status`. A desativação do último ADMIN ativo devolve `422`. O Prontuário não usa mais `X-Usuario-Id` após integrar a #44. Uma negativa autenticada deve resultar em `403` e evento síncrono `AcessoNegado`; ausência/invalidade de token resulta em `401`. A trilha das ações clínicas recebe o `usuarioId` extraído do JWT.

### 3.4 Contrato REST efetivo e por serviço (Projeto Final)

A listagem abaixo diferencia rotas **implementadas** das funcionalidades futuras. A porta externa usa HTTP local no Compose; o endereço de cada rota inclui implicitamente `http://localhost:8080` para o monólito e `http://localhost:8081` para a Agenda. As permissões da Agenda refletem a #42 já integrada; as do Prontuário representam o alvo da #44, ainda pendente.

| Serviço | Método | Rota | Acesso / finalidade |
|---|---|---|---|
| API :8080 | POST | `/api/auth/login` | Público; emite token JWT |
| API :8080 | POST / GET | `/api/usuarios` | ADMIN; cria / lista usuários |
| API :8080 | PATCH | `/api/usuarios/{id}/status` | ADMIN; ativa/desativa, salvo último administrador ativo |
| API :8080 | POST / GET | `/api/pacientes` | RECEPCAO/ADMIN cria; RECEPCAO/PROFISSIONAL/ADMIN lista |
| API :8080 | GET / PUT | `/api/pacientes/{id}` | GET: equipe ou PACIENTE próprio; PUT: RECEPCAO/ADMIN |
| API :8080 | GET | `/api/profissionais/{id}` | Leitura de profissional por ID, usada pela Agenda (PR #48) |
| API :8080 | GET / POST / PUT | `/api/profissionais` e `/api/profissionais/{id}` | Listar, cadastrar e atualizar profissional conforme RBAC |
| API :8080 | GET / POST / PUT | `/api/especialidades` e `/api/especialidades/{id}` | Listar, cadastrar e atualizar especialidade conforme RBAC |
| API :8080 | POST | `/api/consultas/{id}/atendimento` | PROFISSIONAL titular da consulta (alvo #44); registro clínico com chamada remota à Agenda |
| API :8080 | POST | `/api/atendimentos/{id}/complementos` | PROFISSIONAL responsável pela consulta |
| API :8080 | PATCH | `/api/exames/{id}/status` | PROFISSIONAL; apenas status do exame |
| API :8080 | GET | `/api/pacientes/{id}/prontuario?page=` | PROFISSIONAL ou PACIENTE titular |
| API :8080 | GET | `/api/auditoria?pacienteId=&usuarioId=&de=&ate=` | ADMIN; trilha imutável |
| Agenda :8081 | POST | `/api/consultas` | RECEPCAO/ADMIN; marca consulta |
| Agenda :8081 | PATCH | `/api/consultas/{id}` | RECEPCAO/ADMIN; remarca ou cancela |
| Agenda :8081 | GET | `/api/consultas/{id}` | Autenticado: RECEPCAO/ADMIN sem restrição de titularidade; PROFISSIONAL e PACIENTE somente a própria consulta |
| Agenda :8081 | GET | `/api/consultas?data=&profissionalId=` | Autenticado: RECEPCAO/ADMIN por profissional e data; PROFISSIONAL apenas sua agenda; PACIENTE apenas suas consultas, filtradas por vínculo |
| Agenda :8081 | GET | `/api/profissionais/{id}/agenda?data=` | PROFISSIONAL/RECEPCAO/ADMIN; horários livres do profissional informado, sem restrição de titularidade nesta rota |
| Agenda :8081 | POST | `/api/consultas/{id}/realizacao` | PROFISSIONAL titular da consulta; marca realizada de forma idempotente |
| Ambos | GET | `/actuator/health` | Healthcheck operacional |

**Transição:** a Agenda ainda pode ter endpoints legados no monólito até sua remoção final pela #41. Para demonstrar a extração, usar os endpoints de consulta na **porta 8081** e os endpoints clínicos na **porta 8080**. A validação por JWT e as regras de acesso da Agenda estão integradas pela #42 / PR #54.

**Fora do escopo implementado:** RF13/`GET /api/relatorios/consultas` (Relatórios), `/api/profissionais/{id}/disponibilidades`, criação de prescrições e solicitações de exames por rotas públicas, refresh token, SPA e gateway. Esses recursos não aparecem como disponíveis na tabela.

**Erros:** `400` para requisição inválida; `401` para token inválido/ausente; `403` com evento de auditoria em negativa no monólito; `404` para recurso inexistente; `409` para conflito de horário; `405` para método não permitido; `422` para violação de regra (inclui último ADMIN ativo); `503` para falha de dependência REST da Agenda/Cadastro. Não expor dados clínicos ou tokens nas mensagens.

**Consistência distribuída (ADR-007):** o Prontuário persiste o atendimento na transação local e chama `/realizacao` por último; um erro remoto reverte a transação local. A chamada é idempotente, mas não há transação distribuída nem garantia de atomicidade entre os dois bancos.

## 4. Modelo de domínio

> **Nota:** esta seção conserva o modelo conceitual da E2/E3; a divisão física dos processos e bancos no PF é a descrita nas seções 2 e 3.

O modelo parte do guia (seção 10) e foi refinado em três pontos: (1) os módulos se referenciam **só por identificador**, nunca por associação JPA entre módulos (ADR-006); (2) foi acrescentada a entidade `Complemento` para modelar o "somente-anexação" de RN05; (3) foi acrescentado `RegistroAuditoria` para RF12.

![Modelo de domínio do SaúdeCerta](img/modelo-dominio.png)

*Fonte editável: [modelo-dominio.drawio](modelo-dominio.drawio).*

Legenda: linha cheia com losango = composição dentro do mesmo agregado; linha tracejada = referência por identificador entre agregados/módulos. Enumerações: `StatusConsulta {AGENDADA, REALIZADA, CANCELADA}`, `StatusExame {SOLICITADO, REALIZADO, CANCELADO}`, `Perfil {RECEPCAO, PROFISSIONAL, PACIENTE, ADMIN}`, `AcaoAuditoria {LEITURA, CRIACAO, COMPLEMENTO, ACESSO_NEGADO}`. `Cpf` é um objeto de valor que valida o dígito verificador.

### 4.1 Agregados

| Agregado (raiz) | Contém | Invariantes que protege |
|---|---|---|
| `Paciente` | — | RN01 (CPF único entre cadastros ativos) |
| `Profissional` | lista de `Especialidade` (referências) | RF02 (pelo menos uma especialidade) |
| `Consulta` | — | RN02 (um horário por profissional), RN07 (só cancela se AGENDADA) |
| `Atendimento` | `Complemento`, `Prescricao`, `ItemDePrescricao` | RN04 (prescrições vinculadas), RN05 (registro clínico imutável) |
| `SolicitacaoDeExame` | — | RF09: agregado independente com `atendimentoId`; transições SOLICITADO para REALIZADO ou CANCELADO |
| `Usuario` | — | RNF07 (só guarda o hash) |
| `RegistroAuditoria` | — | imutável; só INSERT |

`Prontuario` é a identidade do histórico de um paciente (1:1 com `Paciente`). O campo `prontuarioId` vincula cada `Atendimento` ao histórico, sem composição entre as duas raízes. Para não carregar toda a história em memória, o repositório devolve os atendimentos **paginados** (`historico(pacienteId, page)`). `Atendimento` é raiz do próprio agregado. `SolicitacaoDeExame` também é um agregado independente: possui `atendimentoId`, nasce vinculada a um atendimento existente e pode atualizar somente seu status, sem modificar o registro clínico original.

### 4.2 Onde cada regra de negócio é aplicada

| Regra | Onde é imposta | Como é testada |
|---|---|---|
| RN01 | `Cpf` + `CadastroService` consulta o repositório; coluna derivada `cpf_ativo` com `UNIQUE` (ADR-006) | cadastrar o mesmo CPF duas vezes → erro |
| RN02 | `ValidadorDeDisponibilidade` + `ValidadorDeConflito` (domínio) e restrição `UNIQUE (profissional_id, horario_ocupado)` (ADR-005) | **testes obrigatórios do E3:** slot fora da disponibilidade/grade não grava; dois POSTs concorrentes no mesmo slot resultam em uma criação e um `409`; PATCH de remarcação concorrente não perde o slot anterior |
| RN03 | `Consulta.marcarRealizada(hoje)` recebe a data do `Clock` injetado | consulta futura → erro 422; `Clock` fixo no teste |
| RN04 | `Prescricao` nasce vinculada a `Atendimento`; `SolicitacaoDeExame` é criada por caso de uso que valida `atendimentoId` existente, com FK interna `NOT NULL` | rejeitar prescrição ou solicitação sem atendimento |
| RN05 | `Atendimento` sem setters; `pro_atendimento` aceita apenas INSERT/SELECT; complementos são novos registros, sem alterar o original. O status de `SolicitacaoDeExame` muda em tabela separada (ADR-006) | **teste obrigatório do E3:** atendimento não pode ser alterado/apagado; atualização de status do exame não muda o atendimento |
| RN06 | `AutorizacaoProntuarioPorToken` usa o perfil e o `vinculoId` do JWT; PACIENTE acessa somente o próprio prontuário, RECEPCAO/ADMIN não acessam dados clínicos | Testes da issue #44: matriz de perfis, titularidade, 403 e auditoria |
| RN07 | `Consulta.cancelar()` lança exceção se status ≠ AGENDADA | cancelar consulta REALIZADA → 422 |
| RF09 (status do exame) | `SolicitacaoDeExame` altera somente `status`: SOLICITADO → REALIZADO ou CANCELADO; estados finais não retornam a SOLICITADO. O caso de uso publica `StatusExameAlterado` em `shared.eventos`, com usuário, status anterior, novo status e horário; o `AuditoriaListener` registra o evento de forma síncrona, na mesma transação (ADR-002, RF12). | **Teste obrigatório no E3:** transição válida atualiza o status e gera exatamente um registro de auditoria; transição inválida retorna 422; falha na auditoria reverte a atualização do status. |

---

## 5. Cenários de qualidade

> **Nota:** as metas e os planos de medição desta seção foram definidos na E2/E3; onde não houve aferição documentada, representam objetivos, não resultados comprovados no PF.

Cada cenário segue o formato do guia (fonte, estímulo, artefato, ambiente, resposta, medida) e acrescenta a tática arquitetural usada e a decisão (ADR) que a sustenta. As metas de RNF01–RNF07 vêm da E1; metas marcadas como *meta de projeto* foram definidas pela equipe para tornar o cenário verificável.

| ID | Fonte | Estímulo | Artefato | Ambiente | Resposta | Medida | Tática / ADR |
|---|---|---|---|---|---|---|---|
| **RNF01** Segurança | Usuário autenticado sem perfil clínico (ex.: recepcionista) ou paciente tentando ver prontuário alheio | `GET /api/pacientes/{id}/prontuario` | Prontuário + Segurança | Operação normal | `AccessDeniedHandler` ou `@ControllerAdvice` captura a negativa, publica `AcessoNegado` e o listener síncrono grava o registro antes da resposta `403`; falha de persistência mantém o acesso negado e gera `AUDITORIA_FALHA` e alerta | 100% das tentativas indevidas bloqueadas; tentativas registradas em operação normal | RBAC, titularidade, evento síncrono — ADR-004, ADR-002 |
| **RNF02** Auditabilidade | Profissional | Abre o prontuário de um paciente | Prontuário + Auditoria | Operação normal | Publica `ProntuarioAcessado`; listener grava usuário, paciente, data/hora e ação | Disponível ao admin em ≤ 1 min (E1); *meta de projeto*: ≤ 5 s | Evento assíncrono, registro imutável — ADR-002 |
| **RNF03** Desempenho | Recepcionista | Busca paciente pelo nome | `GET /api/pacientes?nome=` + índice | Uso normal, base de referência da premissa P2 | Lista paginada (20 itens) a partir de índice de nome normalizado | p95 < 2 s. *Meta de projeto*: abrir o histórico (primeira página) também com p95 < 2 s | Índice, paginação, auditoria fora do caminho crítico — ADR-002, ADR-006 |
| **RNF04** Disponibilidade | Falha de processo ou de infraestrutura | A API cai durante o expediente | Contêiner da API | 12 h/dia de funcionamento | Reinício automático pelo Docker (`restart: unless-stopped`); `/actuator/health` indica quando voltou; auditoria pendente é drenada no desligamento ordenado; mecanismos detalhados na seção 2.4 | ≥ 99% por mês no período (≈ 3 h de indisponibilidade tolerada, supondo 26 dias × 12 h); implantações fora do expediente | Healthcheck, política de restart do Docker, backup diário com `pg_dump` — seção 2.4, ADR-001 |
| **RNF05** Modificabilidade | Desenvolvedor | Incluir o módulo Faturamento | Núcleo agenda/prontuário | Evolução futura | Novo módulo usa `AgendaApi` e eventos; nenhum código de `agenda` ou `prontuario` é alterado | ≤ 5 dias de equipe; **0** arquivos alterados em `agenda.domain` e `prontuario.domain` | Módulos, portas, eventos — ADR-001, ADR-003, ADR-006 |
| **RNF06** Usabilidade | Recepcionista | Marca uma consulta simples (UC01) | Agenda (API); a SPA só existe no Projeto Final (P1) | Horário de pico, telefone e balcão ao mesmo tempo | Horários livres em uma chamada; marcação atômica; conflito devolve `409` imediato com mensagem | **No protótipo:** UC01 concluído em no máximo 4 chamadas à API (buscar paciente, listar profissionais, listar horários livres, `POST` da consulta), 5 se o paciente for novo, e nenhuma com novo login. **Meta da E1** (≤ 1 min e ≤ 5 cliques): adiada, só verificável com a SPA | Endpoint de horários livres, `POST` único, sem reautenticação por ação — ADR-005, ADR-004 |
| **RNF07** Credenciais | Revisor de código ou quem tem acesso ao banco | Lê a tabela `usuario` e o código | Segurança | Qualquer | Só existe `senha_hash` (BCrypt com sal); senha nunca é gravada nem logada | 0 ocorrências de senha em texto puro no banco, código ou logs | `BCryptPasswordEncoder` — ADR-004 |

### 5.1 Pontos de tradeoff

Os pares de requisitos que se puxam em direções opostas e como a arquitetura os resolve:

| Tradeoff | Quem perde o quê | Resolução |
|---|---|---|
| **RNF02 × RNF03** — auditar tudo × leitura rápida | Auditoria síncrona penaliza a leitura; assíncrona pode perder um registro se o processo morrer | Auditoria **híbrida**: leitura assíncrona, escrita e acesso negado síncronos, todos por evento (o módulo de negócio não conhece a Auditoria); risco residual declarado e com plano de evolução (outbox). A gravação síncrona na escrita acrescenta um `INSERT` à transação do atendimento; escrita é rara, então o custo é pequeno. ADR-002 |
| **RNF01 × RNF06** — controle forte × recepção ágil | Perfis e confirmações em excesso travam o balcão; token longo amplia a janela de revogação | O perfil é resolvido no login e a autorização por requisição é em memória, sem confirmação por ação. No E3 o JWT expira em 8 h (um turno): a recepção evita relogins durante o turno, mas token emitido não é revogado antes do vencimento; o risco é aceito e refresh revogável fica para o Projeto Final. ADR-004 |
| **RNF05 × esforço** — modularidade × velocidade | Domínio puro com mapeadores dá mais classes | Aceito só nos agregados com regra; custo contido por mapeamento manual simples. ADR-003 |
| **RNF04 × custo** — disponibilidade × simplicidade | Uma instância não tem failover | A meta de 99% em horário comercial é atingível com reinício rápido; réplicas custam mais do que o requisito exige. ADR-001 |
| **RNF02 × RNF03 na escrita** — auditar alterações × gravar rápido | Cada atendimento, prescrição, exame ou complemento ganha um `INSERT` síncrono na mesma transação, e uma falha na auditoria desfaz a alteração clínica | Aceito: escrita é rara perto da leitura, e "nenhuma alteração sem rastro" vale mais que alguns milissegundos. O custo é medido no E3 (seção 5.2): *meta de projeto* de acréscimo p95 < 200 ms no `POST` do atendimento. ADR-002 |

### 5.2 Como cada medida será obtida

Todos os cenários da tabela acima têm fonte, estímulo, artefato, ambiente, resposta e medida. A tabela abaixo diz **como** cada medida é obtida no E3, para que nenhuma fique só como intenção. "Build" é a execução automática da suíte de testes (Maven) a cada push.

| ID | Como medir (ferramenta e procedimento) | Massa de dados e ambiente | Quem mede |
|---|---|---|---|
| **RNF01** | Teste de integração (JUnit + MockMvc) que percorre a matriz de perfis da seção 3.3: cada perfil chama cada rota; espera `403` onde não há permissão e, a cada `403`, confere que existe um `RegistroAuditoria` de acesso negado | Um usuário por perfil, dois pacientes e um prontuário; H2 | Build |
| **RNF02** | Teste de integração que abre um prontuário e consulta `GET /api/auditoria` repetidamente (Awaitility) até o registro aparecer, medindo o tempo decorrido; falha se passar de 5 s (meta de projeto) | Um profissional, um paciente com prontuário e um administrador; H2 | Build |
| **RNF03** | Roteiro de carga com k6: 10 usuários virtuais por 1 min em `GET /api/pacientes?nome=` e no histórico do prontuário; extrai o p95 do relatório do k6. A mesma carga, no `POST` do atendimento com e sem listener de auditoria, mede o custo na escrita da seção 5.1 | Base sintética da premissa P2 (50 mil pacientes, 500 mil consultas) gerada por script; PostgreSQL em contêiner, o mesmo do tier 3, porque o H2 não representa o desempenho real | Integrante responsável pelo Cadastro e pelo Prontuário, uma vez antes da entrega do E3 |
| **RNF04** | Os 99% mensais não podem ser observados em um semestre, então a medida do protótipo é o **tempo de recuperação**: script que derruba o contêiner da API (`docker kill`), consulta `/actuator/health` em laço e mede o tempo até `UP`, repetido 5 vezes (meta: ≤ 1 min). Uma restauração do `pg_dump` em banco limpo é cronometrada uma vez (meta: ≤ 1 h) | Ambiente Docker Compose da seção 2.4 | Integrante responsável pela implantação, uma vez antes da entrega do E3 |
| **RNF05** | Teste ArchUnit no build impede que um módulo novo importe `agenda.domain` ou `prontuario.domain`. Verificação por revisão: um módulo esqueleto `faturamento` é criado em uma branch, e `git diff --stat` deve mostrar 0 arquivos alterados nesses dois pacotes. O "≤ 5 dias de equipe" é uma estimativa e não é medida no protótipo | Código do E3 | Build e revisor do PR |
| **RNF06** | Coleção do Postman com o UC01 inteiro, contando as chamadas à API e se alguma exige novo login. Como a SPA não é entregue no protótipo (P1), os cliques não são medidos; a medida substituta é apresentada na linha do RNF06 da seção 5 | Base de referência da P2 e dois usuários de recepção | Integrante responsável pela Agenda |
| **RNF07** | Teste de integração que cadastra um usuário e lê a coluna `senha_hash`, exigindo o prefixo BCrypt `$2`; a mesma suíte registra uma senha conhecida e a busca em texto no log da execução e no código deve encontrar 0 ocorrências | H2 e log da suíte | Build e revisor do PR |

## 6. Pontos em aberto — situação após a arquitetura do PF

**Concluído no código-base/PRs integrados:** o `agenda-service` existe com API própria e persistência no banco lógico `agenda` (ADR-007); o Prontuário dispõe de `ConsultaPort` e `AgendaRestAdapter`, com timeout e mapeamento de erros REST (#43); o Cadastro fornece `GET /api/profissionais/{id}` (#38/PR #48); login, usuários e a biblioteca de JWT estão no monólito (#39); o Compose sobe `api`, `agenda` e `db`, com dois bancos lógicos e healthchecks (#40); o JWT e a titularidade da Agenda estão integrados (#42 / PR #54).

**Em integração / revisão no momento da elaboração desta atualização:**

- **#41 — remoção das rotas e classes legadas da Agenda no monólito:** conferir o merge do responsável e remover qualquer rota duplicada após a extração.
- **#44 / PR #55 — titularidade e perfis do Prontuário:** a implementação está em revisão, incluindo a restrição do registro de atendimento ao profissional da consulta; o código entra na `main` após aprovação e validação dos testes. A documentação C4 já representa essa integração-alvo.

**Limitações de produto/implantação ainda não resolvidas:**

- **Front-end:** SPA não implementada; demonstração por cliente REST.
- **RF13 (Relatórios):** não há endpoint ou serviço funcional de relatórios.
- **Disponibilidade individual:** grade fixa de agenda, sem API de disponibilidade por profissional.
- **Prescrição e exames:** modelos internos presentes, mas sem rotas públicas de criação; existe alteração de status de solicitação de exame.
- **Sessão/JWT:** token de 8 horas e sem refresh/revogação imediata de um token já emitido, risco aceito no ADR-004.
- **Operação:** single host e único contêiner PostgreSQL, sem alta disponibilidade; backup, TLS externo e supervisão de serviços `unhealthy` não configurados automaticamente pelo Compose.
- **Consistência distribuída:** falta saga/outbox para eliminar a janela de inconsistência entre realização remota e commit do Prontuário (risco aceito no ADR-007).
- **Medições de qualidade:** as evidências de RNF02 (auditabilidade), RNF03 (desempenho) e RNF04 (recuperação após queda) estão registradas em [`docs/rastreabilidade.md`](rastreabilidade.md) no PR #57, ainda pendente de integração. Permanecem sem medição a base de 500 mil consultas da premissa P2 e o tempo de restauração do `pg_dump`. Os ensaios de recuperação não equivalem à comprovação de disponibilidade de 99% em produção.

A revisão de fechamento da issue #45 deverá comparar estes diagramas com os commits efetivamente integrados da #41 e da #44; a #42 já está integrada pelo PR #54. As referências históricas da E2 e E3 nas seções 4 e 5 registram decisões e metas originais; as seções 2, 3 e 6 descrevem a implantação do Projeto Final.

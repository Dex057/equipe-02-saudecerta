# ADR-007 — Extração da Agenda como serviço próprio no Projeto Final

**Status:** Aceita (14/12/2026). Convenções das tabelas de custo/benefício: [README](README.md).

**Contexto.** O Projeto Final exige extrair pelo menos um serviço do monólito, com API própria, mantendo o restante como está. O ADR-001 preparou essa extração com módulos que só se falam por interfaces `*Api` ou por eventos, e o ADR-006 com tabelas por módulo sem FK entre módulos. Os candidatos naturais são a Agenda e o Prontuário (ADR-001, "Quando reavaliar"). O código do E3 mostra o quanto cada um está preso ao resto:

| | Agenda | Prontuário |
|---|---|---|
| Depende de | `CadastroApi`: duas leituras (`buscarPaciente`, `buscarProfissional`), das quais só usa `ativo` | `AgendaApi`: uma leitura (`buscarConsulta`) e uma escrita (`marcarRealizada`) |
| Eventos e auditoria | Nenhum | Publica `ProntuarioAcessado`, `AtendimentoRegistrado` e `StatusExameAlterado`; a auditoria da escrita grava na mesma transação (ADR-002) |
| Tabelas | `age_consulta`, sem FK para outro módulo | Cinco tabelas `pro_` ligadas entre si, com privilégios de somente-anexação (ADR-006) |

**Decisão.**

1. **O serviço:** a Agenda sai do monólito e vira o `agenda-service`, um projeto Spring Boot em `servicos/agenda/`, porta 8081, com banco próprio (`agenda`, no mesmo servidor PostgreSQL). Leva `age_consulta`, as regras RN02, RN03 e RN07 e as rotas públicas de hoje, sem mudar o contrato para o cliente. Cadastro, Prontuário, Segurança e Auditoria continuam no monólito.
2. **Comunicação:** REST síncrono com `RestClient` e timeout de 2 s nos dois sentidos. O `agenda-service` lê o Cadastro (`GET /api/pacientes/{id}`, `GET /api/profissionais/{id}`); o Prontuário lê a consulta (`GET /api/consultas/{id}`) e a marca como realizada (`POST /api/consultas/{id}/realizacao`, rota nova). Serviço do outro lado fora do ar ou lento vira `503` com o envelope de erro, nunca `500`.
3. **Sem gateway:** o cliente chama cada serviço no seu endereço. Sem SPA no protótipo, um gateway seria mais um contêiner sem ganho para a demonstração.
4. **Porta do lado de quem consome:** o Prontuário deixa de depender de `agenda.AgendaApi` e declara a própria porta, implementada por um adaptador REST em `prontuario.infra` (ADR-003). O Prontuário não sabe se a Agenda é local ou remota.
5. **Consistência de `marcarRealizada`:** antes, marcar a consulta e gravar o atendimento cabiam numa transação. Agora são duas. Ordem adotada no Prontuário: confere se a consulta já tem atendimento (`422`), grava o atendimento e chama a `/realizacao` **por último**, ainda dentro da transação local. Se a chamada remota falhar, a transação local desfaz o atendimento. A `/realizacao` é idempotente: repetir numa consulta já REALIZADA devolve `200`, o que permite refazer o registro quando sobra a inconsistência descrita nas consequências. Com isso, o `422` do segundo atendimento, que no E3 vinha da Agenda, passa a vir do Prontuário.
6. **Identidade e segurança:** o mesmo JWT (ADR-004) vale nos dois serviços, com segredo compartilhado. Emissão e validação ficam no componente reutilizável `componentes/seguranca-jwt`, do qual os dois dependem. Nas chamadas entre serviços, o `Authorization` do usuário é repassado: cada serviço aplica as próprias regras de perfil, e a auditoria continua sabendo quem agiu.
7. **Auditoria:** nada muda no ADR-002. A Agenda não tem conteúdo clínico nem publica eventos auditados.

**Alternativas consideradas.**

- **A. Extrair a Agenda** (escolhida).
- **B. Extrair o Prontuário.** Isola o dado mais sensível e mostraria auditoria entre serviços, mas a gravação síncrona da auditoria de escrita (ADR-002) vira chamada remota no caminho crítico ou exige outbox (alternativa D do ADR-002), e os privilégios de somente-anexação do ADR-006 teriam de ser refeitos em outro banco.
- **C. Criar Relatórios (RF13) já como serviço novo.** Só leitura, sem risco de consistência, mas não é uma extração: o RF13 ainda não existe, e o serviço dependeria de dados da Agenda e do Cadastro por API ou por réplica.

| Critério (peso) | A. Agenda | B. Prontuário | C. Relatórios novo |
|---|---|---|---|
| Esforço e prazo do PF (3) | 4 | 2 | 3 |
| Risco de consistência e de perder auditoria — RNF01/RNF02 (3) | 4 | 2 | 5 |
| Atende ao que o PF pede: extração com API própria (2) | 4 | 5 | 2 |
| Desempenho e disponibilidade — RNF03/RNF04 (2) | 3 | 2 | 3 |
| Modificabilidade e independência futura — RNF05 (2) | 4 | 4 | 3 |
| **Total ponderado** | **46** | **34** | **40** |

C fica 6 pontos atrás de A porque perde no critério que o PF avalia diretamente: não extrai nada. B é o que mais exige trabalho e risco no caminho clínico, pelo motivo que o próprio ADR-002 já registrava.

**Consequências.**
(+) O PF ganha um serviço com API, banco e implantação próprios, sem mexer no caminho clínico nem na auditoria.
(+) O componente `seguranca-jwt` é reutilizado de fato por dois serviços, e a porta do Prontuário mostra a regra de dependência funcionando: trocar uma implementação local por uma remota não alterou os casos de uso.
(−) **Dependência nos dois sentidos em tempo de execução:** a Agenda chama o Cadastro e o Prontuário chama a Agenda. Com o monólito fora do ar não se marca consulta, e com a Agenda fora do ar não se registra atendimento. Os dois rodam no mesmo servidor (premissa P4, ADR-001), então o risco é parecido com o de hoje. Evolução possível: a Agenda manter uma cópia local de "paciente ou profissional ativo", atualizada por eventos.
(−) **Inconsistência que sobra:** se a `/realizacao` responder `200` e o commit local falhar depois, a consulta fica REALIZADA sem atendimento. A janela é pequena (o commit vem logo depois da chamada). Mitigação: a `/realizacao` é idempotente, então refazer o registro do atendimento funciona. Garantia completa exigiria saga ou outbox, desproporcionais à escala da clínica.
(−) Uma chamada de rede a mais ao registrar atendimento e ao marcar consulta (até 2 s no pior caso, por causa do timeout). Fica longe da meta do RNF03, que mede a busca de pacientes, e o RNF06 continua com o mesmo número de chamadas do cliente.
(−) A exceção de leitura de Relatórios no ADR-006 deixa de ser possível para a Agenda: quando o RF13 for implementado, os totais de consultas vêm da API do `agenda-service`.
(−) Mais um projeto para compilar e testar, e o componente precisa ser instalado antes (`./mvnw -f componentes/seguranca-jwt/pom.xml install`).

**Quando reavaliar:** se a dependência nos dois sentidos derrubar a agenda com frequência (gatilho para a cópia local por eventos), se a inconsistência de `marcarRealizada` aparecer na prática (gatilho para outbox), ou se o Prontuário precisar de ciclo de deploy próprio.

**Nota do PF (15/12/2026).** Implementada como decidido, com uma diferença em relação ao ADR-004: as negativas de acesso (`403`) em chamadas diretas ao `agenda-service` não viram `AcessoNegado`, porque a trilha de auditoria fica no monólito e o serviço não publica eventos para fora. As rotas da Agenda não têm conteúdo clínico, então a lacuna foi aceita. As negativas do monólito continuam registradas, inclusive quando é a Agenda que responde `403` ao Prontuário (um profissional tentando atender a consulta de outro). Os timeouts de 2 s valem para conexão e leitura; quando o contêiner vizinho está parado, a resolução do nome pode somar alguns segundos na primeira chamada (medido: 5 s na primeira, menos de 0,1 s nas seguintes).

**Rastreia:** RNF05, RNF04, RNF03, RF04, RF05, RF06, RF07, RN03, RF11.

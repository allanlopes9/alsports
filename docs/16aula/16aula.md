# Aula 16 — Ciclo de vida dos tokens: renovação, inatividade, rotação e revogação

## Objetivo

Implementar sessões renováveis no AL Sports sem transformar o access token em
credencial permanente. O access token continua sendo um JWT HS256 *stateless*;
o refresh token é opaco, de uso único, armazenado apenas como hash e organizado
em famílias. A aula cobre emissão, rotação, detecção de reutilização,
expiração por inatividade e absoluta, logout local/global, concorrência real,
testes, OpenAPI, Postman e documentação.

Este documento registra o que foi **efetivamente implementado e medido** no
worktree `alsports-aula16`, branch `aula-16`, a partir do commit base
`6b06ab3` (Aula 15).

---

## Problema orientador

Um access JWT *stateless* resolve a autenticação, mas cria um problema de
política: se ele durar pouco, o usuário precisa digitar a senha o tempo todo;
se durar muito, um token roubado serve por muito tempo. Como renovar a sessão
sem transformar o access token em credencial permanente — e sem consultar o
banco em cada requisição de negócio?

A resposta adotada é separar dois artefatos: um access token de vida curta e um
refresh token opaco, de uso único, com estado mínimo no servidor e rotação a
cada renovação.

## Escopo e limite da entrega

**Entra no escopo:** emissão do par no login, renovação, inatividade e limite
absoluto, famílias, rotação, detecção de reutilização, logout local e global,
concorrência real, migração Liquibase, configuração tipada, contratos HTTP,
OpenAPI, Postman e testes.

**Fora do escopo:** denylist de access tokens, introspecção a cada requisição,
cliente web ou mobile próprio, `localStorage`, cookies HTTP-only, SSO e
alteração das regras de autorização por perfis definidas nas aulas anteriores.

O limite é consciente: o Resource Server continua validando apenas a assinatura
e as claims do JWT. O logout impede novas renovações, não invalida um access
token já emitido.

## Pré-requisitos e marco inicial

- Aulas 12 a 14 concluídas: Security, JWT HS256, perfis e conversor de
  autoridades.
- Aula 15 concluída: baseline com 40 changeSets e entidade `ContaAcesso`.
- PostgreSQL 16 com `alsports_test` disponível e `DB_TEST_PASSWORD` no ambiente.
- Compreensão de `@Transactional`, `@Lock(PESSIMISTIC_WRITE)` e `Clock`.

## Resultados de aprendizagem

Ao concluir a aula, você deve ser capaz de:

- justificar a separação entre access token *stateless* e refresh token com estado;
- explicar por que refresh token opaco reduz superfície de informação;
- explicar por que o servidor guarda somente hash do refresh token;
- distinguir inatividade, expiração absoluta e validade do access token;
- descrever família, rotação e revogação por reutilização;
- implementar consulta bloqueante e `noRollbackFor` para persistir a revogação;
- versionar o schema sem `ddl-auto=update`;
- validar o ciclo com testes de domínio, API e concorrência.

## Mapeamento teoria–prática

| Conceito | Onde aparece no AL Sports |
| --- | --- |
| Access *stateless* | `TokenService`, HS256, validação no filtro do Security |
| Refresh opaco | 32 bytes aleatórios em Base64URL sem padding |
| Armazenamento seguro | apenas SHA-256 em hexadecimal em `token_hash` |
| Família | `familiaId` (UUID) preservado nas rotações |
| Rotação | geração atual marcada como utilizada + novo hash |
| Detecção de reutilização | revogação de todas as gerações ativas, motivo `REUTILIZACAO` |
| Tempo controlado | `Clock` injetado, sem `sleep` nos testes |
| Persistência | `009-sessoes-refresh-token.yaml`, 3 changeSets |
| Configuração | `RefreshTokenProperties`, prefixo `app.security.refresh-token` |
| Concorrência | `@Lock(PESSIMISTIC_WRITE)` em `buscarPorHashParaAtualizacao` |
| Evidência | 396 testes ao final, BUILD SUCCESS no `clean verify` |

## Access token versus refresh token

| Aspecto | Access token | Refresh token |
|---|---|---|
| Formato | JWT assinado HS256 | Sequência opaca Base64URL |
| Conteúdo | `iss`, `sub`, `iat`, `exp`, `jti`, `perfis`, `sid` | Nenhum dado legível |
| Validade | 30 minutos (`PT30M`) | 30 min de inatividade / 8 h absolutos |
| Armazenamento no servidor | Nenhum | somente hash SHA-256 da geração atual e anteriores |
| Uso | `Authorization: Bearer` nas rotas de negócio | corpo de `/refresh` e `/logout` |
| Renovação | não se renova; expira no `exp` | gera novo par na mesma família |

O Resource Server **não consulta** a tabela de sessões a cada requisição. O
`logout` impede novas renovações, mas um access token já emitido continua válido
até seu próprio `exp`. Não há denylist nem introspecção nesta aula.

---

## Os três relógios

1. **Access token**: `iat`/`exp`, absoluto de 30 minutos.
2. **Inatividade do refresh**: 30 minutos desde `ultimaAtividadeEm`.
3. **Limite absoluto da família**: 8 horas desde `criadaEm`, herdado por todas
   as rotações e jamais deslocado.

A expiração ocorre quando o instante atual **atinge ou ultrapassa** o limite.
O limite absoluto é verificado antes da inatividade para que o motivo auditável
seja `EXPIRACAO_ABSOLUTA` quando ambas as condições coincidirem.

`Clock` é injetado na lógica de produção (`JwtConfig` e
`SessaoAutenticacaoService`). Os testes usam relógio controlado e não usam
`sleep`.

---

## Artigo 1 — por que o refresh token é opaco

Um JWT é legível por qualquer pessoa que o possua: payload é apenas Base64URL.
Isso é útil para o access token, cujas claims (`sub`, `perfis`, `sid`) precisam
ser lidas pelo Resource Server sem consulta externa. Para o refresh token, a
mesma propriedade é uma desvantagem: ele expõe identificadores, horários e a
estrutura interna da sessão a quem intercepte o tráfego.

Um token opaco não carrega significado. Quem o vê obtém apenas uma sequência
aleatória; a interpretação exige uma consulta ao servidor. No AL Sports, o valor
é gerado com `SecureRandom` (32 bytes) e codificado em Base64URL sem padding.
Como não há dados legíveis, não há claim para falsificar: o atacante precisa
roubar o valor integral, e a rotação limita o tempo de uso desse valor.

### Stateless e stateful na prática

| | Access token | Refresh token |
| --- | --- | --- |
| Validação | assinatura + claims, local | hash no banco, com lock |
| Consulta ao banco por requisição | não | apenas em `/refresh` e `/logout` |
| Estado no servidor | nenhum | geração atual + histórico da família |
| Impacto de vazamento | válido até `exp` | detectado na reapresentação |

O desenho híbrido mantém as rotas de negócio rápidas e concentra o estado
apenas nos eventos de renovação.

## Artigo 2 — por que armazenar somente o hash

Se o banco for lido por um administrador, por um backup ou por uma injeção de
SQL, ele não deve conter tokens utilizáveis. Por isso a coluna é `token_hash`,
não `token`. O valor opaco aparece somente na resposta do login/refresh e é
reenviado no corpo da próxima requisição.

### Hash de token não é hash de senha

Senha é escolhida pelo usuário, tem baixa entropia e precisa de um hash
deliberadamente caro (BCrypt) para resistir a força bruta offline. Refresh token
é aleatório, de 256 bits, e não pode ser adivinhado; um SHA-256 determinístico é
suficiente e desejável porque a renovação precisa localizar a geração pelo hash
em uma consulta indexada.

Usar BCrypt aqui tornaria a busca por hash impossível sem comparar todos os
registros. Usar SHA-256 em senha seria inaceitável. São mecanismos distintos
para ameaças distintas — o documento registra essa separação explicitamente.

O histórico de gerações já utilizadas é mantido: ele é o que permite detectar
reutilização. Apagar essas linhas eliminaria a capacidade de revogar a família
quando um token antigo voltar a ser apresentado.

## Geração e armazenamento seguro

- `SecureRandom` gera **32 bytes** (256 bits) por refresh token.
- Codificação: **Base64URL sem padding**.
- Persistência: **SHA-256 em hexadecimal de 64 caracteres** no campo
  `token_hash`.
- O valor opaco existe apenas no DTO de resposta e no corpo da requisição
  seguinte. Não é gravado em banco, entidade, log, mensagem de erro,
  documentação nem arquivo.
- Senhas continuam usando BCrypt — hash de senha e hash de refresh token são
  mecanismos distintos.

---

## Artigo 3 — família, rotação e detecção de reutilização

Uma **família** é a unidade lógica de uma sessão. Ela nasce no login com um
`familiaId` aleatório e permanece a mesma em todas as renovações. Cada renovação
cria uma nova **geração** com seu próprio hash e marca a geração anterior como
utilizada.

```text
login        geração 1  (hash h1)  ──┐
refresh  →   geração 2  (hash h2)  ──┤ mesma família, mesmo expiraEm
refresh  →   geração 3  (hash h3)  ──┘
```

Três propriedades tornam isso útil:

1. **Uso único.** Apresentar `h1` depois de `h2` não é um erro qualquer: é um
   sinal de que alguém pode ter copiado o token antigo.
2. **Detecção conservadora.** A reapresentação revoga **todas** as gerações
   ativas, inclusive `h3`. Isso pode encerrar a sessão de um cliente legítimo
   que repetiu uma chamada, mas evita deixar um sucessor possivelmente
   comprometido vivo.
3. **Limite absoluto estável.** `expiraEm` é herdado da família e nunca é
   deslocado pela rotação. Sem isso, renovações sucessivas criariam uma sessão
   teoricamente infinita.

A resposta de erro é sempre a mesma mensagem genérica, sem indicar se o motivo
foi reutilização, revogação, expiração ou conta inativa. A distinção existe no
banco (`motivoRevogacao`) para auditoria, não na resposta HTTP.

### Por que `noRollbackFor` é decisivo

A renovação lança `RefreshTokenInvalidoException` quando detecta reutilização.
Por padrão, o Spring faria rollback e a revogação da família seria perdida — o
atacante poderia tentar de novo. Com
`@Transactional(noRollbackFor = RefreshTokenInvalidoException.class)`, a
revogação é confirmada no PostgreSQL mesmo com resposta 401. O teste
`c10_revogacaoDevePersistirMesmoComResposta401` consulta o banco para provar o
efeito; conferir apenas o status HTTP não seria evidência suficiente.

## Família, rotação e reutilização

No login, uma família é identificada por `UUID.randomUUID()`. Cada renovação:

1. localiza a sessão pelo hash com `PESSIMISTIC_WRITE`;
2. verifica revogação, uso prévio, expiração absoluta, inatividade e situação
   da conta/pessoa;
3. marca a geração atual como utilizada;
4. gera novo refresh token e persiste apenas seu hash;
5. mantém `familiaId` e o `expiraEm` originais;
6. emite novo access token com o mesmo `sid`.

Se um token já utilizado for reapresentado, **todas** as gerações ativas da
família são revogadas com motivo `REUTILIZACAO`, inclusive o sucessor válido
mais recente. A resposta é HTTP 401 genérica.

`@Transactional(noRollbackFor = RefreshTokenInvalidoException.class)` garante
que a revogação seja confirmada no PostgreSQL mesmo quando a resposta HTTP é
401. O teste `c10_revogacaoDevePersistirMesmoComResposta401` verifica o banco,
não apenas o status.

---

## Modelo de domínio

- `SessaoRefreshToken` — entidade JPA com `id`, `conta` (LAZY), `familiaId`,
  `tokenHash`, `criadaEm`, `ultimaAtividadeEm`, `expiraEm`, `utilizadaEm`,
  `revogadaEm`, `motivoRevogacao`.
- `MotivoRevogacaoRefreshToken` — `LOGOUT`, `LOGOUT_GLOBAL`, `INATIVIDADE`,
  `EXPIRACAO_ABSOLUTA`, `REUTILIZACAO`, `CONTA_INATIVA` (persistido como texto).
- Métodos de domínio: `nova`, `marcarUtilizada`, `revogar`,
  `expirouPorInatividade`, `expirouPorLimiteAbsoluto`, `podeRenovar`.
- Transições inválidas (reutilizar, revogar duas vezes, usar após expiração)
  lançam `IllegalStateException`.

Gerações já utilizadas **não são apagadas**: elas permitem detectar
reutilização posterior.

---

## Artigo 4 — versionando o banco sem `ddl-auto=update`

O `ddl-auto=update` do Hibernate altera o schema implicitamente, sem histórico
revisável, sem rollback e com comportamento diferente entre ambientes. Para uma
tabela que guarda estado de autenticação, isso é inaceitável: um índice ausente
em produção pode transformar a renovação em varredura completa e um campo
criado com tipo errado pode quebrar comparações de expiração.

O AL Sports usa Liquibase. A migration `009-sessoes-refresh-token.yaml` é
incluída no mestre depois de `008-contas-acesso.yaml`, respeitando a ordem de
execução. Os três changeSets são: criação da tabela com `TIMESTAMP WITH TIME
ZONE`, FK com `CASCADE` e índices, e constraints de unicidade e domínio.

### Checkpoint 1 — migração

Antes de seguir para o serviço, confirme:

- `SELECT * FROM databasechangelog WHERE id LIKE '009-%'` retorna 3 linhas;
- `sessao_refresh_token` existe com `token_hash UNIQUE`;
- índices por `familia_id`, `conta_id` e `token_hash` existem;
- os checks de `expira_em > criada_em` e de `motivo_revogacao` estão ativos;
- a baseline de 40 changeSets passou a 43.

Se qualquer item faltar, pare: o código de renovação depende dessas garantias.

## Migration

`009-sessoes-refresh-token.yaml`, incluída no changelog mestre após
`008-contas-acesso.yaml`, com três changeSets:

1. criação de `sessao_refresh_token` com `TIMESTAMP WITH TIME ZONE`;
2. FK para `conta_acesso` (CASCADE) e índices por família, conta e hash;
3. unicidade de `token_hash`, CHECK `expira_em > criada_em` e CHECK dos valores
   permitidos de `motivo_revogacao`.

A baseline possuía 40 changeSets; a migration adiciona 3, totalizando **43**.
O material oficial cita 36 changeSets em outro histórico de migrations; o
número real do AL Sports prevalece, sem forçar valores artificiais.

---

## Artigo 5 — configuração tipada e validada

Durações espalhadas como números no código não podem ser alteradas por ambiente
nem validadas no startup. O projeto usa `RefreshTokenProperties` com
`@ConfigurationProperties(prefix = "app.security.refresh-token")` e validação
bean: `idleTimeout` positivo e `absoluteExpiration` positivo e maior que
`idleTimeout`.

As duas variáveis de ambiente (`REFRESH_TOKEN_IDLE_TIMEOUT` e
`REFRESH_TOKEN_ABSOLUTE_EXPIRATION`) foram acrescentadas ao `.env.example` como
valores **não secretos**. O `.env` original não foi lido nem alterado, e nenhum
segredo é exibido em logs ou documentação.

O formato é ISO-8601 de duração (`PT30M`, `PT8H`), coerente com o `exp` do JWT.
`RefreshTokenPropertiesTest` cobre as três fronteiras: duração zero, duração
negativa e absoluta menor ou igual à de inatividade.

## Configurações tipadas

`RefreshTokenProperties`, prefixo `app.security.refresh-token`:

```properties
app.security.refresh-token.idle-timeout=${REFRESH_TOKEN_IDLE_TIMEOUT:PT30M}
app.security.refresh-token.absolute-expiration=${REFRESH_TOKEN_ABSOLUTE_EXPIRATION:PT8H}
```

Validações: `idleTimeout` positivo; `absoluteExpiration` positivo e maior que
`idleTimeout`. As duas variáveis de ambiente foram acrescentadas ao
`.env.example` como valores **não secretos**. O `.env` original não foi lido nem
alterado.

---

## Locking, transações e concorrência

`SessaoRefreshTokenRepository.buscarPorHashParaAtualizacao` usa
`@Lock(PESSIMISTIC_WRITE)` e `join fetch` de `conta` e `pessoa`, evitando
`LazyInitializationException` na validação. O teste
`CicloTokenConcorrenciaTest` usa PostgreSQL real, duas requisições MockMvc
simultâneas e nenhum mock: o resultado observado é **uma renovação 200 e uma
401**, com dois registros na família e exatamente uma geração marcada como
utilizada.

---

## Artigo 6 — consulta bloqueante e transação que confirma a revogação

Duas renovações simultâneas com o mesmo refresh token não podem gerar dois
sucessores válidos. O repository usa `@Lock(LockModeType.PESSIMISTIC_WRITE)` em
`buscarPorHashParaAtualizacao`, com `join fetch` de `conta` e `pessoa`. O lock
serializa o uso da geração; a primeira requisição a marca como utilizada e emite
o sucessor, a segunda encontra `utilizadaEm` preenchido e revoga a família.

O `join fetch` evita `LazyInitializationException` durante a validação de conta
 e pessoa fora do escopo original da consulta. O comportamento é medido com
 PostgreSQL real: `CicloTokenConcorrenciaTest` usa duas requisições MockMvc
 simultâneas, sem mocks e sem `@Transactional` de classe; o resultado observado
 é **uma renovação 200 e uma 401**, com dois registros na família e exatamente
 uma geração marcada como utilizada.

A transação precisa ainda sobreviver à exceção de negócio, como explicado no
Artigo 3.

## Claim `sid`

`TokenService.emitir(Authentication, String sid)` preserva a sobrecarga
original e acrescenta a claim `sid` com o identificador da família quando
informada. HS256, issuer, `exp`, `perfis`, autorização por roles e o conversor
da Aula 14 permanecem inalterados.

---

## Contratos HTTP

| Endpoint | Corpo | Resposta |
|---|---|---|
| `POST /api/autenticacao/login` | `{login, senha}` | 200 com par de tokens |
| `POST /api/autenticacao/refresh` | `{refreshToken}` | 200 com novo par, 401 se inválido |
| `POST /api/autenticacao/logout` | `{refreshToken}` | 204 sempre, sem revelar estado do token |
| `POST /api/autenticacao/logout-todos` | sem corpo, exige Bearer | 204 |

`TokenResponse` expõe `accessToken`, `tokenType`, `expiresIn`, `expiresAt`,
`refreshToken` e `refreshTokenExpiresAt`. Hash, `familiaId` e dados internos
não são serializados.

Erro de refresh: HTTP 401, mensagem exata `Refresh token inválido ou expirado`,
mesmo para token ausente, desconhecido, reutilizado, revogado, expirado ou de
conta inativa. `SecurityConfig` mantém login/refresh/logout públicos, exige
Bearer no logout global e preserva `denyAll` e as regras de perfis anteriores.

---

## Decisão arquitetural do AL Sports

1. **Access token:** manter em memória no cliente; não persistir em
   `localStorage` quando houver cliente web. O projeto ainda não possui cliente
   próprio — esta é a recomendação, não uma implementação existente.
2. **Refresh token:** também em memória, idealmente em *service worker* ou
   canal HTTP-only seguro quando o cliente existir. Decisão final pendente
   porque não há aplicação cliente neste repositório.
3. **Durações:** 30 min de access e inatividade equilibram usabilidade e
   exposição; 8 h de limite absoluto forçam reautenticação diária.
4. **Access token após logout:** continua válido até `exp`; logout não revoga
   JWT já emitido.
5. **Ameaça reduzida pela rotação:** roubo de um refresh token antigo é
   detectado na reapresentação e provoca revogação da família inteira.
6. **Renovações simultâneas:** `PESSIMISTIC_WRITE` seraliza o uso da geração;
   uma vence e a outra recebe 401, sem dois sucessores válidos.

---

## Testes

- `SessaoRefreshTokenTest` — 16 testes de domínio, sem Spring/banco, com
  fronteiras temporais exatas.
- `RefreshTokenPropertiesTest` — 3 testes de validação das durações.
- `CicloTokenApiTest` — 23 testes HTTP com PostgreSQL real e relógio
  controlado, cobrindo os 23 cenários do prompt e a atividade da conta
  bloqueada após emissão.
- `CicloTokenConcorrenciaTest` — 1 teste de concorrência real sem
  `@Transactional` de classe, com limpeza explícita via JDBC.
- Baseline: **353** testes. Final: **396** testes, zero falhas, zero erros,
  zero ignorados.

---

## OpenAPI e Postman

O contrato OpenAPI documenta login, refresh, logout, logout-todos, DTOs
`LoginRequest`, `RefreshTokenRequest`, `TokenResponse`, códigos 200/204/400/401,
mensagem genérica e o esquema Bearer apenas no logout global. O teste
`OpenApiDocumentationTest` verifica esses elementos.

A coleção `docs/postman/AL-Sports-Aula-17.postman_collection.json` preserva as
pastas anteriores e acrescenta a pasta de autorização e ciclo de tokens, hoje
numerada `10 - Autorização e ciclo de tokens` (o nome original era
`02 - Autorização e ciclo de tokens`; a numeração foi ajustada para eliminar a
duplicidade com `02 - Fornecedores`), com 12
requests: login admin, captura do par, criação de operador, login do operador,
rota autorizada, 403 administrativa, renovação, substituição dos tokens,
logout local, 401 na renovação seguinte, uso do access token até `exp` e
logout global. Nenhuma senha pessoal ou token real está na coleção.

---

## Ameaças e riscos residuais

- Access token emitido continua válido até `exp` após logout (decisão
  consciente, sem denylist).
- O cliente ainda não existe; o armazenamento seguro do refresh token depende
  de decisão futura.
- Logs de acesso e proxies reversos devem ser configurados para não registrar
  corpos de `/login`, `/refresh` e `/logout`.
- A detective de reutilização revoga a família de forma conservadora: um
  cliente legítimo que reapresenta token antigo também perde a sessão.
- `logout` local com token desconhecido retorna 204 para não permitir
  enumeração; isso impede o cliente de distinguir sessão já encerrada.

---

## Diagramas de sequência em texto

### Login

```text
Cliente -> /login: {login, senha}
Security -> TokenService: emitir(auth, sid = familiaId)
Service -> SessaoRefreshToken: nova(hash, familia, expiraEm)
Banco <- INSERT sessao_refresh_token
Cliente <- 200: accessToken + refreshToken (opaco)
```

### Renovação normal

```text
Cliente -> /refresh: {refreshToken}
Service -> Repository: buscarPorHashParaAtualizacao (PESSIMISTIC_WRITE)
Service: valida revogação, uso prévio, absoluta, inatividade e conta
Service -> Sessao: marcarUtilizada()
Service -> Sessao: nova(hash do sucessor, mesma família)
Service -> TokenService: emitir(auth, mesmo sid)
Cliente <- 200: novo par de tokens
```

### Reutilização

```text
Cliente -> /refresh: token de geração anterior
Service: utilizaEm != null -> REUTILIZACAO
Service -> todas as gerações ativas: revogar(REUTILIZACAO)
Service -> lança RefreshTokenInvalidoException
Transação: noRollbackFor -> revogação confirmada
Cliente <- 401: mensagem genérica
```

### Logout local e global

```text
/local:  marca apenas a geração informada como LOGOUT -> 204 sempre
/todos: exige Bearer, revoga todas as famílias da conta -> 204
```

## Checkpoints e pontos de quebra

| Ponto | Entrega observável | Como verificar |
| --- | --- | --- |
| A — modelo e migração | Entidade + 3 changeSets aplicados | 43 linhas em `databasechangelog`, tabela e índices presentes |
| B — propriedades e repository | Durações validadas e consulta bloqueante | `RefreshTokenPropertiesTest` passa; `@Lock` presente |
| C — emissão e renovação | Login e `/refresh` devolvem o par | `CicloTokenApiTest` cobre os cenários com relógio controlado |
| D — logout e API | Logout local/global e 401 genérico | Coleção Postman com 12 requests, sem segredos |
| E — evidências | Suíte e portão de cobertura | 396 testes, `clean verify` BUILD SUCCESS |

O ponto de quebra mais frágil é o C: se a revogação por reutilização entrar com
rollback, os testes HTTP passam, mas o atacante continua com família ativa no
banco. Por isso o teste `c10` consulta o banco diretamente.

## Questões de revisão

1. Por que o refresh token é opaco e o access token é legível?
2. Por que SHA-256 é adequado para token e não para senha?
3. O que acontece se o `expiraEm` for deslocado a cada rotação?
4. Por que a detecção de reutilização revoga a família inteira?
5. O que muda se a exceção de refresh causar rollback?
6. Por que o logout não invalida o access token já emitido?
7. Como o teste de concorrência prova que não há dois sucessores válidos?

## Transferência para o projeto temático

Ao adaptar o material, troque apenas o domínio e os nomes de negócio; mantenha
as garantias: token opaco, hash no banco, família com limite absoluto fixo, uso
único, revogação conservadora e resposta de erro genérica. Não substitua essas
decisões por um campo booleano "logado" na entidade do usuário — isso perde o
histórico necessário para detectar reutilização.

## Comandos

```powershell
$u = [Environment]::GetEnvironmentVariable('DB_TEST_PASSWORD','User')
$env:DB_TEST_PASSWORD = $u
mvn test
mvn clean verify
```

O processo Maven precisa receber `DB_TEST_PASSWORD`; a presença foi
confirmada apenas booleanamente e o segredo nunca foi exibido.

## Resultados efetivamente obtidos

- `mvn test`: 396 testes, 0 falhas, 0 erros, BUILD SUCCESS.
- `mvn clean verify`: BUILD SUCCESS e portão JaCoCo aprovado (70% linhas,
  40% branches, limites inalterados).
- Cobertura e changeSets finais são registrados no relatório de entrega da aula.

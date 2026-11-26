# Entrega das aulas 00–17 do AL Sports — Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Entregar as aulas 00–17 do AL Sports com documentação coerente com o histórico do projeto, collection Postman completada e aplicação iniciando e passando nos testes.

**Architecture:** Restaurar o working tree a partir do `HEAD`; alinhar a configuração ao modelo da referência, onde o datasource vive apenas nos perfis; escrever os documentos 00–10 a partir dos snapshots das tags correspondentes; ampliar os documentos 11, 15, 16 e 17; verificar com Maven e subida controlada; agrupar em commit e tag sem push.

**Tech Stack:** Java 21, Spring Boot 4.0.7, PostgreSQL 16, Liquibase, Maven 3.9.16, Markdown, Git.

**Spec:** `docs/superpowers/specs/2026-11-26-entrega-18-aulas-design.md`

## Global Constraints

- Repositório: `C:\Users\allan\AppData\Local\Temp\opencode\alsports-aula17`.
- Branch `aula-17`; `HEAD` e `origin/aula-17` em `b0e8eaa45aa574bfdaa6c7aa9ad475b3f857bc79`.
- 21 tags preservadas; nenhuma tag pode ser movida, substituída ou excluída.
- Não executar push, `--force`, `--tags`, reset, rebase ou amend.
- Não abrir `.env`; não escrever senhas, tokens ou chaves em arquivos, comandos ou saída.
- Não criar bancos, usuários ou senhas do PostgreSQL.
- `spring.profiles.default=none` permanece inalterado.
- `application-test.properties` permanece somente em `src/test/resources`.
- Fonte da verdade dos documentos 00–10: `git show <tag>:<caminho>` da tag da aula.
- Substituições obrigatórias: `suporteos2026→alsports`, `suporteos2026_dev→alsports_dev`, `suporteos2026_test→alsports_test`, `suporteos_app→alsports_app`, `com.curso.suporteos→com.curso.alsports`, `GrupoProduto→CategoriaProduto`, `grupos-produtos→categorias-produtos`.
- Documentos autônomos: sem links `assets/fig*.png` e sem URLs do repositório do professor.
- Referência: `https://raw.githubusercontent.com/jeffersonarpasserini/suporteos2026/main/docs/<NN>aula/<NN>aula.md`.

## Review Focus

1. **Documento de aula inicial descrevendo código de aula posterior** (ex.: JWT na Aula 00) — verificar em cada documento 00–10 que os exemplos vêm da tag daquela aula (Task 3 e Task 4).
2. **Usuário `postgres` ou datasource fixo restante na configuração base** — `git grep -n -E 'datasource\.(url|username|password)|postgres' HEAD -- src/main/resources/application.properties` deve retornar vazio após a Task 2.
3. **Chave JWT didática vazando para o artefato de produção** — confirmar que `src/main/resources/application-test.properties` não existe após a Task 2.
4. **Links quebrados ou números inventados nos documentos** — `git grep -n -E 'assets/fig|jeffersonarpasserini|suporteos' HEAD -- docs` deve retornar vazio após Task 3, Task 4, Task 5 e Task 6.
5. **Suíte quebrando após a mudança de configuração** — `mvn -B clean verify` com perfil `dev` na Task 7.

---

### Task 1: Restaurar o working tree

**Files:**
- Restore: todos os 219 arquivos rastreados no `HEAD`.

**Interfaces:**
- Consumes: estado atual com 218 arquivos ausentes e 0 arquivos não rastreados.
- Produces: worktree limpa com o conteúdo integral do `HEAD`.

- [ ] **Step 1: Confirmar que não há arquivos não rastreados**

Run: `git status --short` e `git ls-files --others --exclude-standard`
Expected: somente entradas ` D`; contagem de não rastreados = 0.

- [ ] **Step 2: Restaurar os arquivos a partir do HEAD**

Run: `git restore --source=HEAD --worktree .`
Expected: exit 0, nenhuma mensagem de erro.

- [ ] **Step 3: Verificar restauração**

Run: `git status --porcelain` e `Test-Path pom.xml`
Expected: nenhuma linha de status; `pom.xml` existe.

- [ ] **Step 4: Verificar integridade do conteúdo**

Run: `git diff --exit-code HEAD`
Expected: exit 0, nenhum conteúdo alterado.

---

### Task 2: Alinhar configuração e instruções de execução

**Files:**
- Modify: `src/main/resources/application.properties`
- Modify: `README.md` (seção Configuração e Maven Wrapper)

**Interfaces:**
- Consumes: `application.properties` com três linhas de datasource no base.
- Produces: base sem datasource; perfis `dev`, `test` e `prod` intactos; README com comando do perfil `dev`.

- [ ] **Step 1: Remover as três linhas de datasource do base**

Em `src/main/resources/application.properties`, remover exatamente:

```properties
spring.datasource.url=jdbc:postgresql://localhost:5432/alsports
spring.datasource.username=postgres
spring.datasource.password=${DB_PASSWORD}
```

Manter `spring.profiles.default=none`, Liquibase, JPA, pageable, JWT e todas as propriedades de segurança.

- [ ] **Step 2: Confirmar que não existe cópia de teste em main resources**

Run: `Test-Path src/main/resources/application-test.properties`
Expected: `False`. Se existir, remover apenas essa cópia; o arquivo legítimo fica em `src/test/resources`.

- [ ] **Step 3: Atualizar o README**

Na seção Configuração, registrar que o datasource é definido pelos perfis `dev`, `test` e `prod`, que a execução normal exige `.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"` e que `DB_USERNAME`/`DB_PASSWORD` pertencem ao perfil `prod`, não ao padrão.

- [ ] **Step 4: Verificar a configuração**

Run: `git grep -n -E 'datasource\.(url|username|password)|postgres' -- src/main/resources/application.properties`
Expected: nenhuma correspondência.

- [ ] **Step 5: Compilar**

Run: `mvn -B -q compile`
Expected: exit 0, sem erros.

---

### Task 3: Documentar as aulas 00 a 05

**Files:**
- Create: `docs/00aula/00aula.md`, `docs/01aula/01aula.md`, `docs/02aula/02aula.md`, `docs/03aula/03aula.md`, `docs/04aula/04aula.md`, `docs/05aula/05aula.md`
- Reference: arquivos `<NN>aula.md` do repositório de referência
- Source: `git show aula-<NN>-<sufixo>:<caminho>`

**Interfaces:**
- Consumes: tabela de tags verificada em `git tag -l 'aula-*'`; estrutura didática da referência.
- Produces: seis documentos com título, apresentação, objetivos, fundamentos, checkpoints, comandos e evidências do AL Sports.

- [ ] **Step 1: Mapear as tags das aulas 00–05**

Run: `git tag -l 'aula-0*'`
Expected: tags `aula-00-inicio`, `aula-01-ambiente`, `aula-02-projeto-spring-boot`, `aula-03-dominio`, `aula-04-jpa-postgresql-liquibase`, `aula-05-repositories-servicos-transacoes`.

- [ ] **Step 2: Escrever cada documento a partir do snapshot da tag**

Para cada `NN` de 00 a 05: buscar o documento de referência, aplicar a estrutura didática e as substituições da seção Global Constraints, e preencher os exemplos com `git show <tag>:<caminho>` daquela aula. A Aula 00 não pode conter código Spring Boot; a Aula 02 introduz o projeto; a Aula 03 contém domínio em Java puro; a Aula 04 contém perfis e Liquibase; a Aula 05 contém repositories, serviços e transações.

Expected: seis arquivos criados, cada um com título `# Aula NN — ...` e seções de evidências com hashes/tags reais do AL Sports.

- [ ] **Step 3: Verificar ausência de conteúdo da referência**

Run: `git grep -n -E 'assets/fig|jeffersonarpasserini|suporteos|GrupoProduto' -- docs/0*aula docs/00aula`
Expected: nenhuma correspondência.

---

### Task 4: Documentar as aulas 06 a 10

**Files:**
- Create: `docs/06aula/06aula.md`, `docs/07aula/07aula.md`, `docs/08aula/08aula.md`, `docs/09aula/09aula.md`, `docs/10aula/10aula.md`
- Source: `git show <tag>:<caminho>`

**Interfaces:**
- Consumes: tags `aula-06-evolucao-modelo-liquibase-diff`, `aula-07-api-rest-dtos-mappers`, `aula-08-crud-filtros-paginacao`, `aula-09-openapi`, `aula-10-vendas`.
- Produces: cinco documentos alinhados ao código de cada marco.

- [ ] **Step 1: Escrever cada documento a partir do snapshot da tag**

Cobrir: evolução de changelog Liquibase com revisão do rascunho (06); DTOs, mapeadores, controllers e Postman (07); CRUD, estoque, paginação e índice funcional (08); OpenAPI com `springdoc` e teste de contrato (09); pessoas, clientes, colaboradores, fornecedores, vendas e estoque fracionado (10). Usar `/api/categorias-produtos` onde a referência usa `/api/grupos-produtos`.

Expected: cinco arquivos criados com comandos e evidências reais.

- [ ] **Step 2: Verificar conteúdo**

Run: `git grep -n -E 'assets/fig|jeffersonarpasserini|suporteos|grupos-produtos' -- docs/06aula docs/07aula docs/08aula docs/09aula docs/10aula`
Expected: nenhuma correspondência.

---

### Task 5: Ampliar as aulas 11 e 16

**Files:**
- Modify: `docs/11aula/11aula.md`
- Modify: `docs/16aula/16aula.md`

**Interfaces:**
- Consumes: conteúdo atual preservado; seções teóricas da referência para as mesmas aulas.
- Produces: documentos com fundamentos, checkpoints e evidências, sem remover texto existente.

- [ ] **Step 1: Acrescentar seções ausentes em `11aula.md`**

Incluir fundamentos de ACID, isolamento, MVCC do PostgreSQL, locking otimista e pessimista, deadlock e ordem de aquisição, mapeamento teoria–prática e pontos de quebra, mantendo o conteúdo atual de concorrência, limpeza e execução.

- [ ] **Step 2: Acrescentar seções ausentes em `16aula.md`**

Incluir problemas orientadores, escopo, pré-requisitos, três relógios, artigos sobre refresh token opaco e hash, família/rotação/reutilização, migração, configuração tipada, locking/transações, ameaças e checkpoints, mantendo o conteúdo atual.

- [ ] **Step 3: Verificar preservação**

Run: `git diff --stat -- docs/11aula/11aula.md docs/16aula/16aula.md`
Expected: apenas inserções; nenhuma linha removida das versões atuais.

---

### Task 6: Ampliar as aulas 15 e 17

**Files:**
- Modify: `docs/15aula/15aula.md`
- Modify: `docs/17aula/17aula.md`

**Interfaces:**
- Consumes: conteúdo atual preservado; seções teóricas da referência.
- Produces: documentos completos sem apagar tabelas de cobertura, números de testes ou histórico V1–V4.

- [ ] **Step 1: Acrescentar seções ausentes em `15aula.md`**

Incluir verificação e validação, erro/defeito/falha, testes como amostras, pirâmide e custo, limites de cada nível, JUnit Jupiter em profundidade, dublês com Mockito, TDD e questões de revisão, mantendo resultados e tabela de cobertura atuais.

- [ ] **Step 2: Acrescentar seções ausentes em `17aula.md`**

Incluir pergunta orientadora, limite de escopo, modelo de ameaça, preventivo e detectivo, por que BCrypt não basta, negação de serviço por lockout, enumeração, correlação por hash, upsert específico do PostgreSQL, fronteira do bloqueio, não repúdio, checkpoints e exercícios, mantendo a seção de correções V1–V4 e as evidências publicadas.

- [ ] **Step 3: Verificar preservação**

Run: `git diff --stat -- docs/15aula/15aula.md docs/17aula/17aula.md`
Expected: apenas inserções; nenhuma linha removida das versões atuais.

---

### Task 7: Verificar build, testes e inicialização

**Files:** nenhum arquivo de código; artefatos gerados em `target/` (ignorados pelo Git).

**Interfaces:**
- Consumes: configuração da Task 2 e documentação das Tasks 3–6.
- Produces: evidência de que a suíte passa e a aplicação responde `OK` no health.

- [ ] **Step 1: Executar o ciclo completo**

Run: `mvn -B clean verify`
Expected: `BUILD SUCCESS`, 0 falhas e 0 erros, portão JaCoCo aprovado (mínimos 70% linhas e 40% branches). Registrar contagem real de testes e cobertura para conferir com o README.

- [ ] **Step 2: Iniciar com perfil dev e consultar health**

Run: iniciar `mvn spring-boot:run -Dspring-boot.run.profiles=dev` em segundo plano; aguardar inicialização; consultar `GET http://localhost:8080/api/health`.
Expected: resposta `OK`; nenhum `FATAL` de autenticação do PostgreSQL nos logs.

- [ ] **Step 3: Encerrar o processo**

Run: encerrar apenas o processo iniciado no passo anterior.
Expected: nenhum processo Maven/Java remanescente da verificação.

- [ ] **Step 4: Conferir worktree**

Run: `git status --short`
Expected: somente arquivos de documentação e configuração alterados/criados; nenhum artefato de `target/` incluído.

---

### Task 8: Consolidar entregável

**Files:**
- Modify: `README.md` (índice do curso, se necessário para linkar os 18 documentos)
- Create: commit e tag anotada em `aula-17`.

**Interfaces:**
- Consumes: todas as tarefas anteriores concluídas e verificadas.
- Produces: commit único na branch `aula-17` e tag anotada; nenhum push.

- [ ] **Step 1: Conferir o conjunto de arquivos**

Run: `git status --short` e `git diff --stat`
Expected: 11 documentos novos (00–10), 4 documentos ampliados (11, 15, 16, 17), `application.properties`, `README.md` e o documento de projeto/plano; nenhum arquivo de produção alterado além da configuração.

- [ ] **Step 2: Ajustar índice do README**

Se houver índice de links para as aulas, incluir entradas para 00–17 apontando para `docs/<NN>aula/<NN>aula.md`.

- [ ] **Step 3: Commit**

Run: `git add <arquivos autorizados>` e `git commit -m "docs: entrega do material das aulas 00 a 17 com collection Postman"`
Expected: commit criado sem `amend`.

- [ ] **Step 4: Tag anotada**

Run: `git tag -a aula-17-material-completo -m "Material completo das aulas 00 a 17 do AL Sports"`
Expected: tag anotada apontando para o commit da Task 8; nenhuma tag antiga alterada.

- [ ] **Step 5: Verificação final sem push**

Run: `git status --short`, `git log -1 --pretty='%H %s'`, `git tag --points-at HEAD`
Expected: worktree limpa; commit e tag presentes; `origin/aula-17` ainda no commit anterior até autorização de push.

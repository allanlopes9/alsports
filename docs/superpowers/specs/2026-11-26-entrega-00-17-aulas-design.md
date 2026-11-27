# Entrega do material das aulas 00–17 do AL Sports — projeto

Data: 2026-11-26
Status: abordagem e design aprovados pelo usuário em 2026-11-26

## Intenção e por quê

Entregar o conjunto completo das aulas 00–17 (00aula a 17aula) do AL Sports com
documentação consistente e projeto que inicie e execute corretamente.

O estado atual tem quatro problemas concretos:

1. O working tree está com 218 de 219 arquivos rastreados ausentes no disco,
   embora o conteúdo esteja íntegro nos objetos do Git e no remoto.
2. Os documentos `00aula` a `10aula` não existem em `docs/`; há apenas resumos
   de três linhas no README e as tags de cada aula.
3. Os documentos 11, 15, 16 e 17 são bem mais curtos que o material de
   referência do mesmo curso.
4. O `application.properties` contém datasource fixo com usuário `postgres`,
   divergente do modelo das aulas, que coloca o datasource apenas nos perfis
   `dev`, `test` e `prod`.

## Goals

- Working tree completo a partir do `HEAD`, sem perda de histórico.
- 18 documentos em `docs/00aula` a `docs/17aula`, com vocabulário do AL Sports.
- Configuração alinhada à referência: datasource somente nos perfis.
- `mvn -B clean verify` concluindo com sucesso.
- Aplicação iniciando com o perfil `dev` e `GET /api/health` respondendo `OK`.
- Evidências já publicadas preservadas: tags, commits e collection Postman.

## Não-goals

- Não alterar regras de negócio, domínio, segurança, controllers ou migrations.
- Não implementar CI, Docker, deploy, health com verificação de banco,
  rollback das migrations antigas nem E2E — isso é prontidão de produção,
  fora do pedido de entrega do material.
- Não alterar usuários ou senhas do PostgreSQL e não criar `.env`.
- Não fazer push sem autorização explícita.

## Anti-goals

- Copiar material com nomes de outro projeto (`suporteos`, `GrupoProduto`,
  `com.curso.suporteos`) para dentro do AL Sports.
- Reescrever histórico, mover tags, usar `--force` ou `--tags`.
- Expor segredos em arquivos, comandos, logs ou saída de terminal.

## Restrições

- Repositório: `C:\Users\allan\AppData\Local\Temp\opencode\alsports-aula17`.
- Branch `aula-17`; `HEAD` e `origin/aula-17` em
  `b0e8eaa45aa574bfdaa6c7aa9ad475b3f857bc79`.
- 21 tags preservadas, incluindo `aula-00-inicio` a
  `aula-17-documentacao-postman`.
- `.env` não existe nesta worktree e não deve ser lido.
- PostgreSQL 16 em execução; Maven 3.9.16 instalado; variáveis de escopo de
  usuário `DB_DEV_PASSWORD`, `DB_TEST_PASSWORD`, `JWT_SECRET` e
  `SPRING_PROFILES_ACTIVE=dev` definidas; `DB_PASSWORD` ausente.
- Referência: `github.com/jeffersonarpasserini/suporteos2026`, arquivos
  `docs/00aula/00aula.md` a `docs/17aula/17aula.md`. É o mesmo curso, mas um
  projeto paralelo, com outro nome de aplicação e outro vocabulário de domínio.

## Abordagens consideradas

**A — Adaptar e completar (escolhida).** Restaurar os arquivos, criar os
documentos 00–10 adaptados do material de referência, ampliar os documentos
11/15/16/17, alinhar a configuração e verificar build e subida. Entrega as aulas
00–17 com material coerente com o código do AL Sports.

**B — Mínimo funcional.** Apenas restaurar, alinhar a configuração e verificar
build e testes. Mais rápido, mas entrega só sete documentos e não atende ao
pedido das aulas 00–17.

**C — Importação literal.** Copiar os 18 documentos da referência sem adaptar.
Rápido, mas introduz contradições com o código: nome de projeto, pacote Java e
entidade `GrupoProduto` divergentes do `CategoriaProduto` real.

A abordagem A foi escolhida porque é a única que satisfaz simultaneamente a
entrega das aulas 00–17 e a consistência com o projeto entregue.

## Decisões de implementação

1. **Restauração.** `git restore --source=HEAD --worktree .`. Seguro porque
   existem zero arquivos não rastreados; nenhum arquivo será sobrescrito.

2. **Documentos 00–10.** Criar um arquivo por aula em `docs/NNaula/NNaula.md`,
   usando a estrutura didática da referência (apresentação, objetivos,
   fundamentos, checkpoints, comandos, evidências, pontos de quebra). Aplicar
   as substituições sistemáticas:

   | Referência | AL Sports |
   | --- | --- |
   | `suporteos2026` | `alsports` |
   | `suporteos2026_dev` / `suporteos2026_test` | `alsports_dev` / `alsports_test` |
   | `suporteos_app` | `alsports_app` |
   | `com.curso.suporteos` | `com.curso.alsports` |
   | `GrupoProduto` / `grupos-produtos` | `CategoriaProduto` / `categorias-produtos` |

   A fonte da verdade para cada documento é o **marco histórico do AL Sports**
   na tag correspondente, lido com `git show <tag>:<caminho>`, e não a narrativa
   da referência. A referência fornece apenas a estrutura didática: apresentação,
   fundamentos, checkpoints, comandos, evidências e pontos de quebra. Exemplos
   de código devem refletir o snapshot daquela aula; por exemplo, o documento
   da Aula 00 não pode descrever código Spring Boot que só aparece na Aula 02.
   Números de testes, hashes e tags citados devem ser os do AL Sports; quando
   não houver evidência local confiável, omitir em vez de inventar.

   Os documentos serão autônomos: não reproduzir links de imagens
   (`assets/fig*.png`) nem URLs do repositório do professor, que não existem
   aqui e não são corrigidos pela tabela de substituição.

3. **Documentos 11, 15, 16 e 17.** Preservar integralmente o conteúdo atual e
   acrescentar as seções didáticas ausentes da referência: fundamentos teóricos,
   checkpoints,sequência de implementação, comandos de verificação e
   discussão de riscos. Não remover tabelas de evidências, números de testes
   nem o histórico das correções V1–V4.

4. **Configuração.** Remover do `application.properties` as linhas
   `spring.datasource.url`, `spring.datasource.username` e
   `spring.datasource.password`, mantendo `spring.profiles.default=none` e os
   arquivos `application-dev.properties` e `application-prod.properties`. O
   `application-test.properties` permanece **apenas** em `src/test/resources`,
   sem cópia em `src/main/resources`, evitando incluir a chave JWT didática no
   artefato de produção. Atualizar o README para deixar explícito que a
   execução normal exige o perfil `dev`.

5. **Verificação.** Executar `mvn -B clean verify` com o Maven instalado e,
   em seguida, iniciar a aplicação com o perfil `dev` por um curto período,
   consultando `GET /api/health`. A pré-verificação já confirmou que os bancos
   `alsports_dev` e `alsports_test` existem e aceitam conexões de
   `alsports_app` com as senhas definidas no escopo de usuário; não é preciso
   criar bancos, usuários ou senhas. Se a inicialização falhar por esquema,
   diagnosticar e corrigir dentro dos limites deste projeto.

6. **Entrega.** Agrupar as alterações em um commit descritivo na branch
   `aula-17` e criar uma tag anotada identifying o material completo. Não
   executar push sem autorização explícita e separada.

## Deixado para o plano

- A ordem exata das etapas e os comandos de verificação.
- A mensagem do commit e o nome da tag anotada.
- A decisão sobre executar a subida da aplicação como verificação final ou
   apenas `mvn -B clean verify`, caso o tempo de inicialização seja longo.

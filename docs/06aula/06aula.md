# Aula 06 — Evolução do modelo e geração assistida de changelogs

## Apresentação

Esta aula evolui o modelo do AL Sports com uma nova entidade (`Fornecedor`) e um
campo decimal de estoque mínimo em `Produto`, e mostra como gerar um rascunho de
migração por comparação de schemas. O ponto central não é "deixar a ferramenta
escrever o changelog": é **gerar um rascunho, revisá-lo e só então incluí-lo no
changelog mestre**.

No marco `aula-06-evolucao-modelo-liquibase-diff`, os arquivos rastreados passam
de 27 para 34 e os changeSets de 6 para 15. Nove changeSets são adicionados em
um único arquivo, `003-fornecedor-e-estoque-minimo.yaml`.

## Problema orientador

Uma entidade nova e um campo novo exigem várias operações de banco: criar
tabela, criar índice único, adicionar coluna, preencher valores, aplicar
`NOT NULL`, criar constraint e criar chave estrangeira. Fazer isso à mão é
repetitivo; copiar o rascunho gerado sem revisão é arriscado. Como obter o
rascunho e transformá-lo em uma migração confiável?

## Resultados de aprendizagem

Ao concluir esta aula, você deve ser capaz de:

- distinguir banco de referência, banco de destino e changelog aplicado;
- explicar por que um diff nunca substitui revisão humana;
- configurar o plugin Liquibase Maven com variáveis de ambiente;
- usar um perfil `schema-reference` sem servidor HTTP e com Liquibase desligado;
- reconhecer a sequência backfill → `NOT NULL` → constraint;
- ler os nove changeSets gerados no marco do AL Sports;
- explicar por que a ordem de inclusão no mestre é a ordem de execução.

## Pré-requisitos

- Projeto da Aula 05 com os seis changeSets aplicados.
- PostgreSQL com bancos descartáveis para `reference` e `diff`.
- Variáveis `DB_REFERENCE_*` e `DB_DIFF_*` definidas no ambiente local.
- Maven 3.9.x e Java 21.

## 1. Geração automática não é migração automática

O plugin compara dois bancos: o **reference** (schema desejado, produzido pelas
entidades atuais) e o **diff/target** (schema anterior, produzido pelo changelog
já aplicado). O resultado é um YAML provisório em `target/liquibase-diff/`.

Esse YAML é uma sugestão. Ele pode conter nomes genéricos, ordem inadequada,
constraints ausentes ou operações que não preservam dados. A decisão final é
humana: revisar, renomear, dividir e só depois incluir no mestre.

> O AL Sports não usa o módulo `liquibase-hibernate7` diretamente: o caminho do
> marco é comparar dois bancos PostgreSQL. Isso reduz diferenças de dialeto
> entre o mapeamento JPA e o banco real.

## 2. Mapeamento teoria–prática

| Conceito | Onde aparece no marco |
| --- | --- |
| Schema desejado | perfil `schema-reference`, `ddl-auto=create` |
| Schema atual | banco `diff` com o changelog anterior aplicado |
| Diferença | `target/liquibase-diff/changelog-gerado.yaml` |
| Migração revisada | `003-fornecedor-e-estoque-minimo.yaml` |
| Execução ordenada | `db.changelog-master.yaml` |

## 3. Evolução do domínio

### Checkpoint 1 — nova entidade

`Fornecedor` entra com identidade, razão social, CNPJ e `Status`:

```java
@Entity
@Table(
        name = "fornecedor",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_fornecedor_cnpj",
                columnNames = "cnpj"))
public class Fornecedor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "razao_social", nullable = false, length = 150)
    private String razaoSocial;

    @Column(nullable = false, length = 14)
    private String cnpj;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;
}
```

O `Status` do marco é um `enum` simples:

```java
public enum Status {
    ATIVO,
    INATIVO
}
```

Também entra `FornecedorRepository extends JpaRepository<Fornecedor, Long>`.
As exceções `RecursoDuplicadoException` e `RecursoNaoEncontradoException` são
introduzidas aqui para dar voz às regras da camada de aplicação.

### Checkpoint 2 — alterar `Produto`

`Produto` passa a ter `estoqueMinimo` como `BigDecimal` e uma associação com
`Fornecedor`. Os testes do marco foram atualizados para preencher
`estoqueMinimo` com `new BigDecimal("0.000")` — sem esse valor, a constraint
`NOT NULL` da nova coluna faria os testes falharem.

## 4. Configuração da geração

### Checkpoint 3 — plugin no `pom.xml`

O marco adiciona `liquibase-maven-plugin` 5.0.3 com:

```xml
<url>${env.DB_DIFF_URL}</url>
<username>${env.DB_DIFF_USERNAME}</username>
<password>${env.DB_DIFF_PASSWORD}</password>
<referenceUrl>${env.DB_REFERENCE_URL}</referenceUrl>
<referenceUsername>${env.DB_REFERENCE_USERNAME}</referenceUsername>
<referencePassword>${env.DB_REFERENCE_PASSWORD}</referencePassword>
<changeLogFile>src/main/resources/db/changelog/db.changelog-master.yaml</changeLogFile>
<diffChangeLogFile>target/liquibase-diff/changelog-gerado.yaml</diffChangeLogFile>
```

A configuração usa **nomes de variáveis**, nunca valores. Suas credenciais
ficam no ambiente local; o repositório não contém senhas.

### Checkpoint 4 — perfil de referência

O arquivo `src/main/resources/application-schema-reference.properties` do marco
contém:

```properties
spring.config.import=optional:file:./.env[.properties]

spring.datasource.url=${DB_REFERENCE_URL}
spring.datasource.username=${DB_REFERENCE_USERNAME}

spring.jpa.hibernate.ddl-auto=create
spring.jpa.show-sql=true

spring.liquibase.enabled=false

spring.main.web-application-type=none
```

Três decisões importam: `ddl-auto=create` gera o schema a partir das entidades;
`spring.liquibase.enabled=false` impede que o changelog mexa nesse banco;
`spring.main.web-application-type=none` encerra a aplicação sem abrir a porta
8080.

### Checkpoint 5 — bancos descartáveis

Use dois bancos temporários, um para `reference` e outro para `diff`. O banco
`diff` deve receber o estado **anterior** do schema. O marco histórico do AL
Sports não inclui um changelog de teste separado para essa preparação: cada
estudante deve preparar seu banco descartável localmente, sem alterar os
changeSets já executados do projeto.

## 5. Comandos do fluxo

```powershell
# 1) gerar o schema das entidades no banco de referência
.\\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=schema-reference"

# 2) gerar o rascunho da diferença
.\\mvnw.cmd liquibase:diff

# 3) inspecionar o rascunho
Get-Content target/liquibase-diff/changelog-gerado.yaml

# 4) validar o projeto inteiro
.\\mvnw.cmd clean test
```

O arquivo gerado em `target/` não é versionado: ele é material de trabalho. O
que vai para o repositório é o YAML revisado em `db/changelog/changes/`.

## 6. Revisão obrigatória do rascunho

Antes de aceitar um trecho gerado, responda:

1. o nome do changeSet identifica a mudança?
2. a ordem preserva dados existentes?
3. há `rollback` para cada operação?
4. constraints e índices foram gerados ou precisam ser escritos?
5. a coluna nova precisa de backfill antes de `NOT NULL`?
6. o diff inventou mudanças em tabelas que não deveriam mudar?

## 7. Migração final do marco

`003-fornecedor-e-estoque-minimo.yaml` contém nove changeSets:

| id | finalidade |
| --- | --- |
| `003-01-create-fornecedor` | cria a tabela `fornecedor` |
| `003-02-unique-cnpj-fornecedor` | índice único `uk_fornecedor_cnpj` |
| `003-03-add-estoque-minimo` | adiciona `estoque_minimo NUMERIC(18,3)` em `produto` |
| `003-04-backfill-estoque-minimo` | preenche valores existentes |
| `003-05-not-null-estoque-minimo` | aplica `NOT NULL` depois do backfill |
| `003-06-check-estoque-minimo` | valida domínio do valor |
| `003-07-add-fornecedor-id` | adiciona `fornecedor_id` em `produto` |
| `003-08-fk-produto-fornecedor` | cria a chave estrangeira |
| `003-09-check-status-fornecedor` | restringe o `status` do fornecedor |

A sequência 03 → 04 → 05 é o padrão correto: primeiro a coluna aceita nulo,
depois os dados antigos são preenchidos, só então a coluna passa a obrigatória.
Inverter essa ordem faria a migração falhar em um banco com produtos já
cadastrados.

## 8. Changelog mestre

```yaml
databaseChangeLog:
  - include:
      file: db/changelog/changes/001-create-categoria-produto.yaml
  - include:
      file: db/changelog/changes/002-create-produto.yaml
  - include:
      file: db/changelog/changes/003-add-fk-produto-categoria.yaml
  - include:
      file: db/changelog/changes/004-add-constraints-produto.yaml
  - include:
      file: db/changelog/changes/003-fornecedor-e-estoque-minimo.yaml
```

O nome `003-fornecedor-...` não significa que a migração vem antes de `004`: a
ordem de execução é a ordem de `include`. O nome é um rótulo temático
herdado do fluxo de geração; o mestre é a autoridade.

## 9. Validação de convergência

Depois de aplicar a migração revisada ao banco de desenvolvimento:

- o `Produto` mapeado com `estoqueMinimo` passa no `ddl-auto=validate`;
- `Fornecedor` existe e tem índice único por CNPJ;
- `fk_produto_fornecedor` existe;
- os quatro testes do marco passam;
- um segundo `mvn liquibase:diff` não deve sugerir mudanças relevantes.

## 10. Diagnóstico orientado por evidências

| Sintoma | Causa provável |
| --- | --- |
| `liquibase:diff` não encontra variáveis | `DB_DIFF_*` ou `DB_REFERENCE_*` ausentes |
| Diff gera tabelas demais | perfil `schema-reference` usou banco errado |
| `Validation failed` para `estoqueMinimo` | coluna não foi adicionada ao banco |
| Falha ao aplicar `NOT NULL` | backfill não executado antes |
| Diff sempre repete a mesma mudança | rascunho não foi incluído no mestre |
| Aplicação abre servidor no perfil de referência | `web-application-type` ausente |

## 11. Segurança e qualidade

- nenhuma credencial é escrita em `pom.xml`, `.properties` ou documento;
- bancos de diff e referência são descartáveis;
- changeSets já aplicados no projeto não são editados;
- cada operação do rascunho passa por revisão antes de entrar no mestre.

## 12. Atividade orientada

1. Crie um `Fornecedor` no seu tema, com uma constraint de unicidade.
2. Adicione uma coluna decimal à entidade principal, com backfill.
3. Gere o rascunho com `liquibase:diff`.
4. Reescreva o rascunho em uma migração legível, com `rollback`.
5. Execute `clean test` e explique por que a ordem das operações é segura.

## 13. Questões de revisão

1. O que diferencia banco de referência de banco de destino?
2. Por que `spring.liquibase.enabled=false` no perfil de referência?
3. Por que o backfill vem antes do `NOT NULL`?
4. O que acontece se um changeSet gerado for incluído sem revisão?
5. Qual arquivo decide a ordem de execução das migrações?

## 14. Checklist e ponto de quebra

- [ ] `Fornecedor`, `Status` e `FornecedorRepository` criados.
- [ ] `Produto.estoqueMinimo` do tipo `BigDecimal`.
- [ ] Plugin Liquibase configurado por variáveis de ambiente.
- [ ] Perfil `schema-reference` sem servidor HTTP e sem Liquibase.
- [ ] Nove changeSets revisados e incluídos no mestre.
- [ ] `clean test` concluído com sucesso.

Você concluiu a aula quando consegue explicar cada um dos nove changeSets e
por que o rascunho gerado não foi usado cru.

## Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-06-evolucao-modelo-liquibase-diff` |
| Commit | `14329706b868e8e42727b1896a4cd04337358bc9` |
| Arquivos rastreados | 34 |
| Classes Java | 16 |
| Testes (`@Test`) | 4 |
| ChangeSets no total | 15 (6 anteriores + 9 novos) |
| Versão do plugin Liquibase Maven | 5.0.3 |

### Comandos de verificação

```bash
git show aula-06-evolucao-modelo-liquibase-diff:src/main/resources/db/changelog/changes/003-fornecedor-e-estoque-minimo.yaml
git show aula-06-evolucao-modelo-liquibase-diff:src/main/resources/db/changelog/db.changelog-master.yaml
git diff --stat aula-05-repositories-servicos-transacoes aula-06-evolucao-modelo-liquibase-diff
```

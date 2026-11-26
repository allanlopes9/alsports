# Aula 04 — Persistência com JPA, PostgreSQL, perfis e Liquibase

## Apresentação da aula

Esta aula liga o modelo Java ao PostgreSQL. No marco
`aula-04-jpa-postgresql-liquibase`, o AL Sports ganha repositories, services,
controllers, um changelog mestre e três changeSets ativos. O número de arquivos
rastreados sobe de 13 para 24, e 11 classes Java passam a existir.

O marco também registra uma decisão que será corrigida na Aula 05: a senha do
banco estava escrita diretamente em `application.properties`. O valor não é
reproduzido neste documento. A evolução para variáveis de ambiente é tratada
na próxima aula.

## Problema orientador

Como persistir entidades Java em um banco relacional sem deixar que o Hibernate
crie ou altere tabelas por conta própria, e como manter esse esquema sob
controle de versão?

## Resultados de aprendizagem

- descrever o desencontro entre modelo orientado a objetos e modelo relacional;
- explicar migração de banco como histórico executável;
- configurar `ddl-auto=validate` e um changelog do Liquibase;
- identificar um `changeSet`, sua chave, autor, mudanças e rollback;
- mapear entidades e relacionamento com JPA;
- executar a aplicação e consultar o histórico de migrações.

## Pré-requisitos

- Projeto da Aula 03.
- PostgreSQL 16 instalado e em execução.
- Noções de SQL (`CREATE TABLE`, chave primária, chave estrangeira).

## 1. Modelo mental da persistência

Objetos vivem em memória, têm identidade e referências. Tabelas vivem em disco,
têm linhas e chaves. O mapeamento objeto-relacional traduz um para o outro, mas
as semânticas não são idênticas: herança, coleções e nulidade precisam de
decisões explícitas.

## 2. O desencontro objeto-relacional

| Orientado a objetos | Relacional |
| --- | --- |
| Classe | Tabela |
| Objeto | Linha |
| Campo | Coluna |
| Referência | Chave estrangeira |
| Coleção | Relacionamento um-para-muitos |

O JPA oferece anotações para descrever essa tradução. O Hibernate implementa a
especificação e executa o SQL.

## 3. Migração como histórico executável

Um arquivo de migration não é apenas um script: é uma decisão versionada com
identificador, autor e ordem de aplicação. O Liquibase registra o que já foi
aplicado e evita repetir changeSets. Isso permite reconstruir um banco do zero
e comparar ambientes.

## 4. Integridade em camadas

A integridade aparece em três níveis:

1. **Banco:** `NOT NULL`, chaves, constraints;
2. **JPA:** mapeamento coerente com o esquema;
3. **Aplicação:** validação e regras de negócio.

`spring.jpa.hibernate.ddl-auto=validate` impede que o Hibernate crie tabelas:
ele apenas confere se o mapeamento corresponde ao esquema existente.

## 5. Perfis e configuração externa

O Spring Boot permite separar configurações por perfil. No marco desta aula,
porém, ainda não havia perfis: o datasource estava no arquivo base. A Aula 05
introduz `application-dev.properties`, `application-test.properties` e
`spring.profiles.default=none`.

> Nunca versionar a senha real. O marco histórico continha uma credencial
> direta; ela foi substituída por variáveis na Aula 05 e não é copiada aqui.

## 6. Mapeamento teoria–prática

| Conceito | Onde aparece no marco |
| --- | --- |
| Entidade | `model/CategoriaProduto`, `model/Produto` |
| Chave primária | coluna `id BIGINT` com `autoIncrement` |
| Relacionamento | `categoria_id` + `fk_produto_categoria` |
| Repository | `CategoriaProdutoRepository`, `ProdutoRepository` |
| Service | `CategoriaProdutoService`, `ProdutoService` |
| Controller | `CategoriaProdutoController`, `ProdutoController` |
| Migração | 3 changeSets ativos no changelog mestre |

## 7. Checkpoint 1 — dependências de persistência

O `pom.xml` passa a incluir os starters de JPA e Liquibase e o driver
PostgreSQL. Sem o driver, a inicialização falha com erro de classe de conexão
não encontrada; sem o starter Liquibase, o changelog não é executado.

## 8. Checkpoint 2 — banco e usuário

O projeto usa o banco `alsports` neste marco. Em ambientes de estudo posteriores
passam a existir `alsports_dev` e `alsports_test`, ambos acessíveis pelo usuário
`alsports_app`. Nenhuma senha ou criação de usuário pertence ao repositório.

## 9. Checkpoint 3 — configuração do marco

```properties
spring.application.name=alsports

spring.datasource.url=jdbc:postgresql://localhost:5432/alsports
spring.datasource.username=postgres
# senha omitida: estava no arquivo original e foi corrigida na Aula 05

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.show-sql=true
spring.jpa.properties.hibernate.format_sql=true

spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml
```

## 10. Checkpoint 4 — changelog mestre

```yaml
databaseChangeLog:
  - include:
      file: db/changelog/changes/001-create-categoria-produto.yaml

  - include:
      file: db/changelog/changes/002-create-produto.yaml

  - include:
      file: db/changelog/changes/003-add-fk-produto-categoria.yaml
```

O arquivo `001-create-grupo-produto.yaml` existe no marco, mas **não** é
incluído no changelog mestre: é um rascunho da versão anterior do tema. Ele é
removido na Aula 05. Este é um exemplo concreto de por que a ordem de inclusão
e o conteúdo do mestre importam mais do que a presença de um arquivo em
`db/changelog/changes`.

## 11. Anatomia de um `changeSet`

```yaml
- changeSet:
    id: 001-01-create-categoria-produto
    author: curso-spring-2026
    comment: Cria a tabela que classifica os produtos.
    changes:
      - createTable:
          tableName: categoria_produto
          columns:
            - column:
                name: id
                type: BIGINT
                autoIncrement: true
                constraints:
                  primaryKey: true
                  primaryKeyName: pk_categoria_produto
                  nullable: false
    rollback:
      - dropTable:
          tableName: categoria_produto
```

A chave `id` identifica a mudança; `author` registra responsabilidade;
`changes` descreve a operação; `rollback` documenta como desfazê-la.

## 12. Migração 002 — produto

O changeSet `002-create-produto` cria a tabela `produto` com `id`, `nome`,
`quantidade INTEGER`, `preco DECIMAL(10,2)`, `data_cadastro DATE`, `ativo`,
`categoria_id BIGINT` e `unidade_medida`. As colunas são `NOT NULL`.

## 13. Migração 003 — relacionamento

```yaml
- changeSet:
    id: 003-01-add-fk-produto-categoria
    author: allan
    comment: Cria o relacionamento entre produto e categoria de produto.
    changes:
      - addForeignKeyConstraint:
          baseTableName: produto
          baseColumnNames: categoria_id
          referencedTableName: categoria_produto
          referencedColumnNames: id
          constraintName: fk_produto_categoria
```

## 14. Mapeamento JPA do marco

As entidades recebem anotações de mapeamento para tabela e colunas. O campo
`categoria` de `Produto` passa a ser relacionado à entidade
`CategoriaProduto`. O `id` é gerado pela estratégia configurada no mapeamento.

## 15. Repositories e services

```java
public interface ProdutoRepository extends JpaRepository<Produto, Long> {
}
```

Os services do marco chamam `save`, `findAll`, `findById`, `existsById` e
`deleteById`. Eles ainda não usam `@Transactional`: a Aula 05 introduz a
anotação e o experimento de rollback.

## 16. Primeira execução e verificação

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Na inicialização, o Liquibase aplica os três changeSets. Para conferir o
histórico no banco:

```sql
SELECT id, author, orderexecuted, exectype
FROM databasechangelog
ORDER BY orderexecuted;
```

## 17. Diagnóstico orientado por evidências

| Sintoma | Causa provável |
| --- | --- |
| Falha de autenticação do PostgreSQL | credencial local incorreta |
| Hibernate reclama que tabela não existe | changelog não executado ou esquema divergente |
| `Validation failed` | mapeamento diferente do esquema |
| `changeSet` já aplicado com hash divergente | arquivo alterado depois de executado |
| Tabela criada automaticamente | `ddl-auto` não está `validate` |

Alterar um changeSet já executado é problemático: o Liquibase detecta a
diferença por checksum. A forma correta de evoluir é criar um novo changeSet.

## 18. Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-04-jpa-postgresql-liquibase` |
| Commit | `bc636705d4e35a760754953859a27c8f3b5174a5` |
| Arquivos rastreados | 24 |
| Classes Java | 11 |
| ChangeSets incluídos no mestre | 3 |
| ChangeSets em arquivo rascunho não incluído | 2 |
| Testes (`@Test`) | 1 (`contextLoads`) |
| `ddl-auto` | `validate` |

## 19. Segurança e qualidade

- senha não pertence ao repositório;
- migration aplicada não deve ser editada;
- rollback deve ser escrito junto com a mudança;
- `ddl-auto=validate` transforma divergência de esquema em falha explícita;
- cada changeSet deve ser pequeno e identificável.

## 20. Transferência para o tema do estudante

Substitua `categoria_produto` e `produto` pelas tabelas do seu domínio, mantendo
a sequência: criar entidade de classificação, criar entidade principal, criar
relacionamento, validar esquema.

## 21. Atividade orientada

1. Leia os três changeSets incluídos e o rascunho não incluído.
2. Suba a aplicação e consulte `databasechangelog`.
3. Altere deliberadamente um tipo no mapeamento JPA e observe a falha de
   validação; restaure em seguida.
4. Escreva um novo changeSet para uma coluna adicional, sem editar os antigos.

## 22. Questões de revisão

1. Por que `ddl-auto=validate` é preferível a `update`?
2. O que acontece se um changeSet executado for modificado?
3. Por que o rascunho `001-create-grupo-produto.yaml` não deve estar no mestre?
4. O que a constraint `fk_produto_categoria` garante?
5. Por que a senha do banco não pode estar no `application.properties`?

## Checklist do estudante

- [ ] Starter JPA, Liquibase e driver PostgreSQL presentes.
- [ ] `ddl-auto=validate` configurado.
- [ ] Changelog mestre com três inclusões.
- [ ] Tabelas criadas pelo Liquibase.
- [ ] Histórico consultado em `databasechangelog`.
- [ ] Nenhuma senha versionada.

## Ponto de quebra da Aula 04

Você concluiu esta aula quando consegue recriar o esquema a partir do
changelog, explicar cada changeSet e demonstrar que o Hibernate não altera o
banco por conta própria.

### Comandos de verificação

```bash
git show aula-04-jpa-postgresql-liquibase:src/main/resources/db/changelog/db.changelog-master.yaml
git ls-tree -r --name-only aula-04-jpa-postgresql-liquibase
./mvnw clean test
```

# Aula 05 — Spring Data JPA, repositories, serviços e transações

## Apresentação da aula

Esta aula organiza o acesso a dados em camadas e introduz transações com
`@Transactional`. No marco `aula-05-repositories-servicos-transacoes`, o AL
Sports passa a ter 27 arquivos, 6 changeSets e 4 testes. O rascunho de migration
da aula anterior é removido, as credenciais saem do arquivo base e entram nas
variáveis de ambiente, e o experimento de rollback é escrito como teste.

## Problema orientador

Como evitar que a regra de negócio fique espalhada entre controllers e
repositories, e como garantir que um conjunto de alterações no banco seja
aplicado por completo — ou não aplicado?

## Resultados de aprendizagem

- explicar o papel de repository, service e domínio;
- descrever proxies do Spring Data JPA e consultas derivadas;
- aplicar `@Transactional` e `@Transactional(readOnly = true)`;
- explicar dirty checking e rollback;
- usar `.env.example` como contrato de variáveis, sem versionar segredos;
- ler os quatro testes do marco como especificação executável.

## Pré-requisitos

- Projeto da Aula 04 com esquema criado pelo Liquibase.
- Bancos `alsports_dev` e `alsports_test` disponíveis para o usuário da
  aplicação (quando usados; nenhuma criação é feita pelo repositório).

## 1. Repository, serviço e domínio

| Camada | Responsabilidade |
| --- | --- |
| Controller | traduzir HTTP para chamadas de aplicação |
| Service | regras de aplicação e transação |
| Repository | acesso ao banco |
| Domínio | conceitos e invariantes do negócio |

O controller não deve decidir regras; o repository não deve conter regras de
negócio; o service coordena.

## 2. Spring Data JPA e proxies

Você declara uma interface que estende `JpaRepository<T, ID>`. Em tempo de
execução, o Spring cria um proxy que implementa métodos padrão e interpreta
nomes de métodos. Isso elimina grande parte do SQL repetitivo.

## 3. Consultas derivadas

O marco usa:

```java
public interface ProdutoRepository extends JpaRepository<Produto, Long> {

    Optional<Produto> findByNomeIgnoreCase(String nome);

    boolean existsByNomeIgnoreCase(String nome);
}
```

O nome do método é a consulta: `findByNomeIgnoreCase` gera uma busca
case-insensitive por nome; `existsBy...` gera uma verificação de existência.
Quando a consulta fica complexa, o nome fica ilegível — nesse caso, use
`@Query` ou Specifications.

## 4. Transação

Uma transação agrupa operações com as propriedades ACID: atomicidade,
consistência, isolamento e durabilidade. `@Transactional` abre a transação no
início do método e faz commit ao final, ou rollback se houver exceção não
capturada adequadamente.

`@Transactional(readOnly = true)` sinaliza operações de leitura, permitindo
otimizações no provedor e evitando dirty checking desnecessário.

## 5. Ciclo de vida e dirty checking

O JPA mantém entidades gerenciadas. Se você altera um campo de uma entidade
gerenciada dentro de uma transação, o Hibernate detecta a mudança no flush e
gera o `UPDATE` — isso é **dirty checking**. Não é preciso chamar `save` para
alterar uma entidade já gerenciada.

O serviço de produto do marco demonstra isso em `atualizar`: ele busca a
entidade, altera os campos e retorna sem chamar `repository.save`.

## 6. Checkpoint 1 — repositories

```java
public interface CategoriaProdutoRepository
        extends JpaRepository<CategoriaProduto, Long> {
}
```

`JpaRepository` já fornece `save`, `findById`, `findAll`, `existsById` e
`deleteById`. Métodos adicionais aparecem conforme a necessidade.

## 7. Checkpoint 2 — exceções da aplicação

O marco introduz exceções como `RecursoDuplicadoException` e
`RecursoNaoEncontradoException`. Elas transformam condições de domínio em
erros explícitos, em vez de retornar `null`.

```java
if (repository.existsByNomeIgnoreCase(produto.getNome())) {
    throw new RecursoDuplicadoException(
            "Já existe um produto com o nome: " + produto.getNome());
}
```

Esse trecho pertence ao service, não ao controller.

## 8. Checkpoint 3 — serviço de categorias

`CategoriaProdutoService` concentra as operações de categoria e usa injeção por
construtor:

```java
@Service
public class CategoriaProdutoService {

    private final CategoriaProdutoRepository repository;

    public CategoriaProdutoService(CategoriaProdutoRepository repository) {
        this.repository = repository;
    }
}
```

Injeção por construtor deixa as dependências explícitas e o campo `final`.

## 9. Checkpoint 4 — serviço de produtos

O serviço de produtos usa `@Transactional` nas operações de escrita e
`@Transactional(readOnly = true)` nas leituras:

```java
@Transactional
public Produto salvar(Produto produto) { ... }

@Transactional(readOnly = true)
public List<Produto> listar() { ... }
```

Ele também contém um método didático para observar rollback:

```java
@Transactional
public Produto salvarEFalhar(Produto produto) {
    Produto produtoSalvo = repository.save(produto);
    throw new RuntimeException("Erro proposital para testar rollback");
}
```

O teste correspondente verifica que o produto **não** permanece no banco.

## 10. Testes transacionais

Os quatro testes do marco estão em
`src/test/java/com/curso/alsports/AlsportsApplicationTests.java`, com
`@SpringBootTest` e `@ActiveProfiles("test")` — é o perfil de teste, não o de
desenvolvimento, que fornece o datasource durante a suíte:

| Teste | O que especifica |
| --- | --- |
| `deveSalvarProduto` | persistência de um produto válido |
| `deveBuscarProdutoPorNome` | consulta derivada case-insensitive |
| `deveAtualizarProdutoComDirtyChecking` | alteração de entidade gerenciada |
| `deveFazerRollbackQuandoOcorrerErro` | desfazer escrita após exceção |

### Experimento de rollback

O teste de rollback é a prova executável de que a transação funciona: ele chama
`salvarEFalhar`, captura a exceção e consulta o banco para confirmar que nada
foi persistido.

## 11. Checkpoint 5 — configuração externa

O `.env.example` passa a listar os nomes das variáveis:

```properties
# Desenvolvimento
DB_DEV_URL=jdbc:postgresql://localhost:5432/alsports_dev
DB_DEV_USERNAME=alsports_app

# Testes
DB_TEST_URL=jdbc:postgresql://localhost:5432/alsports_test
DB_TEST_USERNAME=alsports_app

# Produção
DB_URL=jdbc:postgresql://servidor:5432/banco
DB_USERNAME=usuario_da_aplicacao
```

Os valores de senha são placeholders locais e não são reproduzidos aqui. O
arquivo `.env` real não é versionado.

O `application.properties` adota `spring.profiles.default=none` e deixa o
datasource para os perfis:

```properties
spring.application.name=alsports
spring.profiles.default=none

spring.liquibase.change-log=classpath:db/changelog/db.changelog-master.yaml

spring.jpa.hibernate.ddl-auto=validate
spring.jpa.open-in-view=false
```

`application-dev.properties` e `application-test.properties` importam o `.env`
local de forma opcional e usam `DB_DEV_*` e `DB_TEST_*`. Sem ativar um perfil,
não há datasource — decisão que permanece até o estado atual do projeto.

## 12. Checkpoint 6 — migração 004

O rascunho `001-create-grupo-produto.yaml` é removido e entra
`004-add-constraints-produto.yaml`, com três changeSets:

| id | finalidade |
| --- | --- |
| `004-01-unique-nome-produto` | garante nome único |
| `004-02-check-quantidade-produto` | impede quantidade negativa |
| `004-03-check-preco-produto` | impede preço negativo |

Cada um traz `rollback` explícito.

## 13. Execução

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Perfil `dev` é necessário porque o arquivo base não tem datasource. Para
testes, o perfil `test` é usado pela configuração de teste.

## 14. Erros comuns

| Sintoma | Causa provável |
| --- | --- |
| `No qualifying bean` para o repository | pacote fora da varredura ou perfil sem datasource |
| `LazyInitializationException` | acesso a relação fora da transação |
| UPDATE não aparece | entidade não gerenciada ou transação ausente |
| Rollback não acontece | exceção capturada antes de sair do método transacionado |
| Falha de conexão | perfil não ativado ou variáveis ausentes |
| Constraint violada no teste | dados de teste reaproveitados sem limpeza |

## 15. Atividade de transferência

Implemente repository e service para a entidade principal do seu tema,
incluindo uma consulta derivada, uma exceção de duplicidade e um teste de
rollback.

## 16. Questões de revisão

1. Por que o service, e não o controller, decide duplicidade?
2. O que o proxy do Spring Data JPA faz com `existsByNomeIgnoreCase`?
3. Por que `readOnly = true` é útil?
4. O que dirty checking evita no código?
5. Como um teste prova que o rollback aconteceu?

## 17. Avaliação

A avaliação observa se as camadas estão separadas, se as transações estão nos
métodos corretos, se as exceções são explícitas e se os quatro testes do marco
passam.

## 18. Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-05-repositories-servicos-transacoes` |
| Commit | `0c1d928b90d03d48d2a713d2475948ce2dbd3cb7` |
| Arquivos rastreados | 27 |
| ChangeSets no mestre | 6 |
| Testes (`@Test`) | 4 |
| Perfil padrão | `none` |
| Datasource | somente nos perfis `dev` e `test` neste marco |

## Checklist do estudante

- [ ] Repositories estendendo `JpaRepository`.
- [ ] Consultas derivadas por nome.
- [ ] Services com injeção por construtor.
- [ ] `@Transactional` e `@Transactional(readOnly = true)` aplicados.
- [ ] Teste de rollback executado com sucesso.
- [ ] `.env.example` com nomes de variáveis e sem segredos.
- [ ] Rascunho de migration removido.

## Ponto de quebra da Aula 05

Você concluiu esta aula quando os quatro testes passam e consegue explicar,
sem olhar o código, por que `salvarEFalhar` não deixa registro no banco.

### Comandos de verificação

```bash
git show aula-05-repositories-servicos-transacoes:src/main/java/com/curso/alsports/service/ProdutoService.java
git show aula-05-repositories-servicos-transacoes:src/test/java/com/curso/alsports/AlsportsApplicationTests.java
./mvnw.cmd clean test
```

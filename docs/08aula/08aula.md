# Aula 08 — CRUD completo, estoque, filtros e paginação

## Apresentação

Esta aula fecha o CRUD do AL Sports e torna a listagem utilizável em escala:
filtros combináveis, paginação, ordenação controlada e movimentação de estoque.
O marco `aula-08-crud-filtros-paginacao` tem 69 arquivos rastreados, 44 arquivos
Java e 61 testes — um salto de 25 para 61 testes em relação à aula anterior.

## Problema orientador

Como oferecer uma listagem que combine vários critérios sem escrever uma
consulta para cada combinação, e como devolver essa listagem em páginas sem
expor ao cliente a capacidade de ordenar por qualquer coluna do banco?

## Resultados de aprendizagem

- modelar operações de estoque como comportamento do domínio;
- usar `Specification` do JPA para filtros combináveis;
- aplicar `Pageable`, `PaginaResponse` e limites de tamanho;
- restringir campos de ordenação permitidos;
- traduzir violações de integridade em 400 e 409;
- escrever testes para páginas negativas, tamanho excessivo e filtros inválidos;
- atualizar a coleção Postman com os novos cenários.

## Pré-requisitos

- Aula 07 com os 22 changeSets aplicados.
- Entendimento de `JpaRepository`, `Pageable` e MockMvc.

## 1. Contrato desenvolvido

### Produtos

| Método | Rota | Efeito |
| --- | --- | --- |
| `POST` | `/api/produtos` | cria produto (201) |
| `GET` | `/api/produtos` | lista filtrada e paginada (200) |
| `GET` | `/api/produtos/{id}` | busca por ID (200/404) |
| `PUT` | `/api/produtos/{id}` | substitui/atualiza (200/404) |
| `DELETE` | `/api/produtos/{id}` | exclui (204/409) |
| `POST` | `/api/produtos/{id}/estoque/entradas` | entrada de estoque |
| `POST` | `/api/produtos/{id}/estoque/saidas` | saída de estoque |
| `PUT` | `/api/produtos/{id}/status` | ativa/inativa |

### Categorias

| Método | Rota | Efeito |
| --- | --- | --- |
| `POST` | `/api/categorias` | cria categoria |
| `GET` | `/api/categorias` | lista paginada |
| `GET` | `/api/categorias/{id}` | busca por ID |
| `PUT` | `/api/categorias/{id}` | atualiza |
| `PUT` | `/api/categorias/{id}/status` | ativa/inativa |
| `DELETE` | `/api/categorias/{id}` | exclui, salvo se em uso |

## 2. Semântica HTTP antes do código

Antes de implementar, decida o que a operação significa. `DELETE` de uma
categoria com produtos associados não pode apagar o registro sem quebrar o
histórico: o marco responde `409` com `RecursoEmUsoException`. Uma saída de
estoque maior que o saldo também é conflito de estado, não erro de sintaxe.

Já um filtro com `quantidadeMinima` negativa é erro do cliente: `400` via
`IllegalArgumentException` mappings no `GlobalExceptionHandler`.

## 3. Checkpoint 1 — evolução do domínio

O `Produto` do marco deixa de ser um recipiente de getters e setters e passa a
proteger suas regras:

```java
public void receberEstoque(Integer quantidade) {
    if (quantidade == null || quantidade <= 0) {
        throw new IllegalArgumentException(
            "A quantidade da movimentação deve ser positiva");
    }
    this.quantidade += quantidade;
}

public void retirarEstoque(Integer quantidade) {
    if (quantidade == null || quantidade <= 0) {
        throw new IllegalArgumentException(...);
    }
    if (quantidade > this.quantidade) {
        throw new IllegalArgumentException(...);
    }
    this.quantidade -= quantidade;
}
```

Também existem `alterarNome`, `alterarPreco`, `alterarEstoqueMinimo`,
`alterarCategoria`, `alterarFornecedor`, `ativar` e `inativar`. O controller
chama esses métodos; ele não altera campos diretamente.

## 4. Checkpoint 2 — integridade no banco

O índice funcional `uk_categoria_produto_nome_ci` já vinha do changeSet
`006-02-unique-nome-categoria` e é usado aqui para garantir nomes únicos
ignorando caixa e espaços:

```sql
CREATE UNIQUE INDEX IF NOT EXISTS uk_categoria_produto_nome_ci
ON categoria_produto (LOWER(TRIM(nome)));
```

Há ainda `RecursoEmUsoException`, que transforma a tentativa de excluir uma
categoria com produtos em `409 Conflict`.

## 5. Checkpoint 3 — DTOs específicos

Novos DTOs entram no marco:

| DTO | Uso |
| --- | --- |
| `ProdutoUpdateRequest` | atualização sem exigir todos os campos |
| `CategoriaProdutoUpdateRequest` | atualização parcial de categoria |
| `StatusRequest` | corpo para ativar/inativar |
| `MovimentacaoEstoqueRequest` | quantidade da movimentação |
| `PaginaResponse<T>` | envelope de listagem paginada |

`PaginaResponse` expõe `conteudo`, `pagina`, `tamanho`, `totalElementos`,
`totalPaginas`, `primeira` e `ultima`. O cliente recebe metadados sem precisar
adivinhar quantas páginas existem.

## 6. Checkpoint 4 — repositories e filtros

`ProdutoSpecification.comFiltros(...)` combina sete critérios opcionais:

```java
public static Specification<Produto> comFiltros(
        String nome,
        Boolean ativo,
        Long categoriaId,
        Long fornecedorId,
        Integer quantidadeMinima,
        Integer quantidadeMaxima,
        Boolean abaixoEstoqueMinimo) {
    return (root, query, criteriaBuilder) -> {
        Predicate filtro = criteriaBuilder.conjunction();
        // cada parâmetro não nulo acrescenta uma condição
        return filtro;
    };
}
```

O filtro `abaixoEstoqueMinimo` compara `quantidade` com `estoqueMinimo` no
banco — não em memória. Isso evita trazer todos os registros para a aplicação.

## 7. Checkpoint 5 — paginação e ordenação segura

O controller recebe:

```java
@GetMapping
public ResponseEntity<PaginaResponse<ProdutoResponse>> listar(
        @RequestParam(required = false) String nome,
        @RequestParam(required = false) Boolean ativo,
        @RequestParam(required = false) Long categoriaId,
        @RequestParam(required = false) Long fornecedorId,
        @RequestParam(required = false) Integer quantidadeMinima,
        @RequestParam(required = false) Integer quantidadeMaxima,
        @RequestParam(required = false) Boolean abaixoEstoqueMinimo,
        @PageableDefault(size = 20, sort = "id",
            direction = Sort.Direction.ASC) Pageable pageable) { ... }
```

E o service valida a ordenação:

```java
private static final Set<String> CAMPOS_ORDENACAO = Set.of(
    "id", "codigoBarras", "nome", "quantidade", "estoqueMinimo",
    "preco", "dataCadastro", "ativo", "unidadeMedida");
```

Qualquer outra propriedade em `sort` produz `400`. Sem essa lista, um cliente
poderia ordenar por coluna inexistente ou sensível e transformar a API em um
vetor de erro.

O `application.properties` do marco passa a declarar:

```properties
spring.data.web.pageable.default-page-size=20
spring.data.web.pageable.max-page-size=100
```

Essas duas propriedades permanecem no estado atual do projeto, onde o
datasource vive somente nos perfis (ver Aula 05 e README).

## 8. Checkpoint 6 — serviços transacionados

`ProdutoService` mantém `@Transactional` nas escritas e
`@Transactional(readOnly = true)` nas leituras. O método `cadastrar` busca
categoria e fornecedor antes de salvar e falha com `RecursoNaoEncontradoException`
quando não existem. Os métodos `receberEstoque` e `retirarEstoque` carregam a
entidade, chamam o método de domínio e deixam o dirty checking persistir a
alteração.

## 9. Checkpoint 7 — erros

`GlobalExceptionHandler` passa a tratar também:

| Exceção | Status |
| --- | --- |
| `RecursoEmUsoException` | 409 |
| `IllegalArgumentException` | 400 |

É por esse caminho que "categoria com produtos", "saída maior que o saldo" e
"campo de ordenação inválido" viram respostas previsíveis.

## 10. Executando e testando manualmente

```powershell
.\\mvnw.cmd clean test
.\\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
```

Exemplos de consultas:

```text
GET /api/produtos?nome=bola&ativo=true&categoriaId=1&page=0&size=10&sort=nome,asc
GET /api/produtos?abaixoEstoqueMinimo=true&page=0&size=20
POST /api/produtos/1/estoque/entradas  { "quantidade": 5 }
POST /api/produtos/1/estoque/saidas    { "quantidade": 2 }
PUT  /api/produtos/1/status            { "ativo": false }
```

## 11. Testes automatizados

O marco tem 61 testes. Categorias representativas:

- paginação: `deveNormalizarPaginaNegativaParaPrimeiraPagina`,
  `deveLimitarTamanhoExcessivoAoMaximoPermitido`,
  `deveRejeitarCampoDeOrdenacaoNaoPermitido`;
- filtros: `deveCombinarFiltrosNaListagemDeProdutos`,
  `deveBuscarProdutosPorCategoria`;
- estoque: `deveReceberEstoquePelaApi`, `deveRetirarEstoquePelaApi`,
  `deveRejeitarSaidaMaiorQueEstoqueDisponivel`;
- integridade: `deveExcluirCategoriaSemProdutosPelaApi`,
  `deveRetornar409AoExcluirCategoriaComProdutosPelaApi`;
- rollback: `deveFazerRollbackQuandoCategoriaNaoExistir`.

## 12. Coleção Postman

A coleção `docs/postman/AL-Sports-Aula-07.postman_collection.json` é ampliada
no marco para cobrir filtros, paginação, movimentações de estoque e erros. Ao
adaptar o material, mantenha o mesmo princípio: cada requisito novo precisa de
um pedido na coleção e de um teste automatizado correspondente.

## 13. Diagnóstico orientado por evidências

| Sintoma | Causa provável |
| --- | --- |
| Lista ignora filtro | parâmetro ausente na assinatura do controller |
| `400` ao ordenar por `preco` | campo fora da lista permitida |
| Tamanho de página sempre 20 | `size` não enviado ou valor acima do máximo |
| Entrada de estoque não persiste | método de domínio não foi chamado dentro da transação |
| Saída aceita saldo negativo | validação de quantidade não está no domínio |
| Exclusão de categoria retorna 204 indevidamente | checagem de produtos associados ausente |
| `409` em nome repetido com caixa diferente | índice funcional não aplicado |

## 14. Transferência para o tema individual

Substitua os sete filtros por critérios do seu domínio e mantenha a estrutura:
parâmetros opcionais no controller, `Specification` no repository, validação de
ordenação no service e envelope `PaginaResponse`.

## 15. Atividade orientada

1. Implemente entrada e saída de estoque no domínio, com regras de sinal e saldo.
2. Crie um `Specification` com pelo menos três filtros combináveis.
3. Implemente listagem paginada com campos de ordenação permitidos.
4. Escreva testes para página negativa, tamanho excessivo e campo inválido.
5. Atualize a coleção Postman com os novos cenários.

## 16. Questões de revisão

1. Por que a regra de saldo pertence ao domínio e não ao controller?
2. O que muda quando o filtro é aplicado no banco em vez de em memória?
3. Por que limitar os campos de `sort`?
4. O que `PaginaResponse` entrega que um `List` não entrega?
5. Por que excluir categoria em uso retorna 409 e não 400?

## 17. Checklist e ponto de quebra

- [ ] CRUD completo de produtos e categorias funcionando.
- [ ] Entradas e saídas de estoque com validação de saldo.
- [ ] Sete filtros combináveis em `Specification`.
- [ ] `PaginaResponse` com metadados de paginação.
- [ ] Ordenação restrita a campos permitidos.
- [ ] 61 testes do marco executados com sucesso.

Você concluiu a aula quando consegue listar produtos com qualquer combinação
dos filtros e explicar por que um campo de ordenação não permitido retorna 400.

## Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-08-crud-filtros-paginacao` |
| Commit | `7ba705372ca40bb7d3b0c59095ca2150444a836c` |
| Arquivos rastreados | 69 |
| Arquivos Java | 44 |
| Testes (`@Test`) | 61 |
| ChangeSets no total | 22 |
| Filtros de produto | 7 |
| Campos de ordenação permitidos | 9 |

### Comandos de verificação

```bash
git show aula-08-crud-filtros-paginacao:src/main/java/com/curso/alsports/repository/ProdutoSpecification.java
git show aula-08-crud-filtros-paginacao:src/main/java/com/curso/alsports/dto/PaginaResponse.java
git diff --stat aula-07-api-rest-dtos-mappers aula-08-crud-filtros-paginacao
```

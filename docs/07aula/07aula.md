# Aula 07 — API REST, DTOs, mapeadores e testes com Postman

## Apresentação

Esta aula expõe o domínio do AL Sports como API REST. O marco
`aula-07-api-rest-dtos-mappers` cria a camada web completa: controllers, DTOs de
entrada e saída, mapeadores manuais, validação Bean Validation e um contrato
padronizado de erros. A coleção Postman do marco registra os cenários positivos
e negativos.

Os números do marco mostram a mudança de escala: 60 arquivos rastreados, 35
arquivos Java e 25 testes, contra 34 arquivos e 4 testes na aula anterior.

## Problema orientador

Como publicar entidades de domínio sem expor diretamente seu estado interno,
mantendo validação de entrada, respostas previsíveis e um lugar único para
traduzir exceções em códigos HTTP?

## Resultados de aprendizagem

- separar entidade de domínio e DTO de transporte;
- aplicar Bean Validation em DTOs de requisição;
- escrever mapeadores manuais com `@Component`;
- desenhar controllers com `ResponseEntity` e códigos HTTP corretos;
- centralizar o tratamento de erros em `@RestControllerAdvice`;
- executar uma coleção Postman cobrindo 200, 201, 400, 404 e 409;
- relacionar migrações de código de barras e de categorias ao contrato.

## Pré-requisitos

- Aula 06 concluída, com 15 changeSets aplicados.
- Noções de JSON, HTTP e JUnit.
- Postman ou outro cliente HTTP (por exemplo, `curl`).

## 1. Arquitetura da camada web

```text
Cliente HTTP
   → Controller (REST + validação)
       → Mapeador (Request → Entity)
           → Service (regras e transação)
               → Repository (banco)
       ← Mapeador (Entity → Response)
   ← ResponseEntity + ErroResponse (quando falha)
```

A entidade `Produto` não é retornada diretamente. O cliente recebe
`ProdutoResponse`, um recorte controlado do estado. Isso evita acoplamento
entre o contrato público e o modelo interno.

## 2. Mapeamento teoria–prática

| Conceito | Onde aparece no marco |
| --- | --- |
| DTO de entrada | `CategoriaProdutoRequest`, `ProdutoRequest`, `FornecedorRequest` |
| DTO de saída | `CategoriaProdutoResponse`, `ProdutoResponse`, `FornecedorResponse` |
| Mapeador manual | `ProdutoMapper`, `CategoriaProdutoMapper`, `FornecedorMapper` |
| Validação | anotações `jakarta.validation` nos Requests |
| Controller | pacote `controller`, três classes |
| Erro padronizado | `ErroResponse`, `ApiError`, `GlobalExceptionHandler` |
| Evidência HTTP | coleção Postman e `docs/postman/aula-07-status-http.md` |

## 3. Os três recursos publicados

O marco usa estes prefixos, conferidos nos controllers:

| Recurso | Prefixo | Operações |
| --- | --- | --- |
| Categorias | `/api/categorias` | POST, GET (lista), GET `{id}`, PUT `{id}`, DELETE `{id}` |
| Produtos | `/api/produtos` | POST, GET (lista), GET `{id}`, PUT `{id}`, DELETE `{id}` |
| Fornecedores | `/api/fornecedores` | POST, GET (lista), GET `{id}` |

> Esses são os caminhos reais do AL Sports, verificáveis com
> `git show <tag>:<controller>`. O vocabulário do projeto é `categoria`, não
> outro sinônimo de classificação; quando você adaptar material de outro curso,
> traduza os exemplos para estes caminhos em vez de inventar uma rota nova.

## 4. Ponto de quebra 1 — DTOs e validação de entrada

`ProdutoRequest` do marco valida os dados antes de chegarem ao service:

```java
@NotBlank
@Size(max = 50)
private String codigoBarras;

@NotBlank
@Size(max = 150)
private String nome;

@NotNull
@PositiveOrZero
private Integer quantidade;

@NotNull
@DecimalMin(value = "0.000")
private BigDecimal estoqueMinimo;

@NotNull
@DecimalMin(value = "0.00")
private BigDecimal preco;

@NotNull
@Positive
private Long categoriaId;

@Positive
private Long fornecedorId;
```

`@Valid @RequestBody` no controller dispara a validação. Sem ele, as anotações
são apenas decoração e uma requisição inválida chega ao service.

## 5. Ponto de quebra 2 — mapeadores manuais

O `ProdutoMapper` é um `@Component` com duas dependências: o mapeador de
categorias e o de fornecedores. Ele converte Request em entidade e entidade em
Response:

```java
@Component
public class ProdutoMapper {

    private final CategoriaProdutoMapper categoriaProdutoMapper;
    private final FornecedorMapper fornecedorMapper;

    public ProdutoMapper(
            CategoriaProdutoMapper categoriaProdutoMapper,
            FornecedorMapper fornecedorMapper) {
        this.categoriaProdutoMapper = categoriaProdutoMapper;
        this.fornecedorMapper = fornecedorMapper;
    }

    public ProdutoResponse toResponse(Produto produto) {
        ProdutoResponse response = new ProdutoResponse();
        response.setId(produto.getId());
        response.setCodigoBarras(produto.getCodigoBarras());
        response.setNome(produto.getNome());
        // campos escalares...
        if (produto.getCategoria() != null) {
            response.setCategoria(
                categoriaProdutoMapper.toResponse(produto.getCategoria()));
        }
        if (produto.getFornecedor() != null) {
            response.setFornecedor(
                fornecedorMapper.toResponse(produto.getFornecedor()));
        }
        return response;
    }

    public Produto toEntity(ProdutoRequest request) {
        Produto produto = new Produto();
        produto.setCodigoBarras(request.getCodigoBarras());
        // demais campos...
        return produto;
    }
}
```

O mapper **não** resolve `categoriaId` ou `fornecedorId`: isso é responsabilidade
do service, que busca as entidades associadas e aplica regras. Mapeador manual
foi a escolha didática; em projetos maiores, ferramentas de mapeamento podem
substituí-lo, mas não eliminam a necessidade de DTOs.

## 6. Ponto de quebra 3 — controllers REST

```java
@PostMapping
public ResponseEntity<ProdutoResponse> salvar(
        @Valid @RequestBody ProdutoRequest request) {

    Produto produto = produtoMapper.toEntity(request);
    Produto produtoSalvo = service.cadastrar(
        produto, request.getCategoriaId(), request.getFornecedorId());

    return ResponseEntity
        .created(URI.create("/api/produtos/" + produtoSalvo.getId()))
        .body(produtoMapper.toResponse(produtoSalvo));
}
```

Pontos observáveis:

- `201 Created` com cabeçalho `Location` na criação;
- `200 OK` nas consultas;
- `204 No Content` na exclusão (`ResponseEntity<Void>`);
- leituras e escritas delegadas ao service;
- conversão de entidade para DTO feita antes da resposta.

## 7. Ponto de quebra 4 — contrato padronizado de erros

`GlobalExceptionHandler` usa `@RestControllerAdvice` e concentra os mapeamentos:

| Exceção | Status |
| --- | --- |
| `RecursoNaoEncontradoException` | 404 |
| `RecursoDuplicadoException` | 409 |
| `MethodArgumentNotValidException` | 400 |
| `HttpMessageNotReadableException` | 400 |

`ErroResponse` carrega `timestamp`, `status`, `erro`, `mensagem`, `path` e
`fields` (quando há erro por campo). Assim o cliente não precisa interpretar
textos livres nem formatos diferentes por controller.

## 8. Migrações que sustentam o contrato

Além dos nove changeSets da Aula 06, o marco adiciona sete:

`005-add-codigo-barras-produto.yaml` (5 changeSets):

| id | finalidade |
| --- | --- |
| `005-01-add-codigo-barras-produto` | adiciona a coluna |
| `005-02-backfill-codigo-barras-produto` | preenche registros antigos |
| `005-03-not-null-codigo-barras-produto` | torna obrigatória |
| `005-04-unique-codigo-barras-produto` | garante unicidade |
| `005-05-check-codigo-barras-produto` | valida o formato |

`006-consolidate-categorias.yaml` (2 changeSets):

| id | finalidade |
| --- | --- |
| `006-01-consolidate-categorias` | consolida nomes repetidos |
| `006-02-unique-nome-categoria` | cria índice único de nome |

Total no marco: **22 changeSets**. A unicidade de código de barras e de nome de
categoria é o que permite responder `409` com segurança.

## 9. Ponto de quebra 5 — testes da camada web

O marco tem 25 testes `@Test`. Entre eles:

- `deveCriarProdutoPelaApi`;
- `deveRetornar400QuandoProdutoForInvalido`;
- `deveRetornar404QuandoProdutoNaoExistir`;
- `deveRetornar409QuandoCodigoBarrasForDuplicado`;
- `deveRetornar400QuandoJsonForMalformado`;
- `deveBuscarProdutosPorCategoria`;
- `deveFazerRollbackQuandoCategoriaNaoExistir`.

Os testes usam `MockMvc`, `@SpringBootTest`, `@AutoConfigureMockMvc` e
`@ActiveProfiles("test")`. Eles exercitam o contrato HTTP sem subir uma porta
real.

## 10. Laboratório com Postman

A coleção `docs/postman/AL-Sports-Aula-07.postman_collection.json` está
organizada em grupos:

```text
AL Sports - Aula 07
├── 00 - Health (Verificar API)
├── 01 - Categorias (Criar categoria)
├── 02 - Fornecedores (Criar fornecedores)
└── 03 - Produtos
    ├── Criar produto
    ├── Buscar produto
    ├── Listar produtos
    ├── Produto inválido - 400
    ├── Produto inexistente - 404
    ├── Produto duplicado - 409
    └── JSON malformado - 400
```

Roteiro sugerido:

1. subir a aplicação com o perfil `dev`;
2. executar `Verificar API` e conferir `OK`;
3. criar uma categoria e guardar o `id` obtido;
4. criar um fornecedor e guardar o `id`;
5. criar um produto com esses IDs e conferir `201` + `Location`;
6. repetir o nome/código de barras e conferir `409`;
7. enviar campo obrigatório vazio e conferir `400` com `fields`;
8. consultar um ID inexistente e conferir `404`;
9. enviar JSON malformado e conferir `400`.

## 11. Execução

```powershell
.\\mvnw.cmd clean test
.\\mvnw.cmd spring-boot:run "-Dspring-boot.run.profiles=dev"
curl.exe http://localhost:8080/api/health
```

## 12. Diagnóstico orientado por evidências

| Sintoma | Causa provável |
| --- | --- |
| Validação não dispara | faltou `@Valid` no parâmetro do controller |
| Campo ignorado no JSON | DTO sem setter/getter compatível |
| `409` inesperado ao criar produto | código de barras já existe no banco de teste |
| `404` em recurso recém-criado | ID usado de outro ambiente |
| Resposta expõe campos internos | controller retornou a entidade em vez do DTO |
| Erro com formato diferente do esperado | exceção não está no `GlobalExceptionHandler` |
| Coleção Postman falha só no novo banco | ordem de criação de categoria/fornecedor |

## 13. Atividade orientada

1. Implemente DTOs de request e response para a entidade principal do seu tema.
2. Escreva um mapeador manual com `@Component`.
3. Crie um controller com POST, GET por ID e GET de lista.
4. Adicione validação e um `@RestControllerAdvice` com pelo menos 400 e 404.
5. Registre os cenários em uma coleção Postman e rode a suíte de testes.

## 14. Questões de revisão

1. Por que não retornar a entidade JPA diretamente?
2. O que `@Valid` muda na requisição?
3. Quem resolve `categoriaId` em uma entidade `Produto`: mapper ou service?
4. Por que 201 e não 200 na criação?
5. O que ganhamos com um formato único de erro?

## 15. Checklist e ponto de quebra

- [ ] DTOs de entrada e saída criados.
- [ ] Mapeadores manuais injetados por construtor.
- [ ] Controllers com `ResponseEntity` e códigos corretos.
- [ ] `@RestControllerAdvice` com 400, 404 e 409.
- [ ] 25 testes do marco executados com sucesso.
- [ ] Coleção Postman executada do health ao cenário de duplicidade.

Você concluiu a aula quando um colega consegue usar sua API apenas com a
coleção Postman, sem conhecer o código.

## Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-07-api-rest-dtos-mappers` |
| Commit | `8a4a6c69f0c88ab752dc7c3c24e081d42752a288` |
| Arquivos rastreados | 60 |
| Arquivos Java | 35 |
| Testes (`@Test`) | 25 |
| ChangeSets no total | 22 |
| Recursos REST | categorias, produtos, fornecedores |
| Coleção Postman | `docs/postman/AL-Sports-Aula-07.postman_collection.json` |

### Comandos de verificação

```bash
git show aula-07-api-rest-dtos-mappers:src/main/java/com/curso/alsports/controller/ProdutoController.java
git show aula-07-api-rest-dtos-mappers:src/main/java/com/curso/alsports/dto/ProdutoMapper.java
git show aula-07-api-rest-dtos-mappers:docs/postman/AL-Sports-Aula-07.postman_collection.json
```

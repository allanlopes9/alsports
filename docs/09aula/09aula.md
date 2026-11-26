# Aula 09 — OpenAPI: contrato executável e documentação da API

## Apresentação

Esta aula torna explícito o contrato que a API já cumpria. O marco
`aula-09-openapi` adiciona o springdoc, um bean `OpenAPI`, anotações descritivas
em controllers e DTOs e um teste que consulta o próprio documento `/v3/api-docs`.
O resultado é uma documentação gerada a partir do código e verificada pela
suíte de testes — não um arquivo mantido à mão.

O marco tem 71 arquivos rastreados, 46 arquivos Java e 62 testes.

## Problema orientador

Como garantir que a documentação da API não fique desatualizada em relação ao
código e como publicar a interface de forma controlada em cada ambiente?

## Resultados de aprendizagem

- explicar OpenAPI, Swagger UI e springdoc e suas funções distintas;
- adicionar a dependência de integração ao `pom.xml`;
- configurar título, versão e contato da API com um bean `OpenAPI`;
- descrever operações com `@Operation`, `@Tag`, `@ApiResponse` e `@Schema`;
- ler um documento OpenAPI (paths, methods, responses, schemas);
- desabilitar a documentação no perfil de produção;
- escrever um teste de contrato sobre `/v3/api-docs`.

## Pré-requisitos

- Aula 08 concluída, com CRUD, filtros e paginação funcionando.
- Entendimento de JSON e de anotações Java.

## 1. O problema do contrato implícito

Sem documentação, o cliente descobre a API por tentativa: quais parâmetros
existem, quais campos voltam, quais erros são possíveis. Com o código aberto,
ainda é preciso ler controllers e DTOs para reconstruir o contrato. O OpenAPI
resolve isso publicando uma descrição estruturada no formato JSON/YAML.

## 2. OpenAPI, Swagger UI e springdoc

| Item | Papel |
| --- | --- |
| OpenAPI | especificação do formato do documento de contrato |
| Swagger UI | interface web que consome o documento e permite testar chamadas |
| springdoc | biblioteca que gera o documento e a UI a partir de uma aplicação Spring |

O documento e a interface são coisas diferentes. Desabilitar a UI em produção
não impede, por si só, que o documento exista: as duas propriedades são
independentes.

## 3. Mapeamento teoria–prática

| Conceito | Onde aparece no marco |
| --- | --- |
| Integração | dependência `springdoc-openapi-starter-webmvc-ui` 3.1.1 |
| Identidade da API | `config/OpenApiConfig.java` |
| Descrição de recursos | `@Tag` nos controllers |
| Descrição de operações | `@Operation` e `@ApiResponse` nos métodos |
| Descrição de modelos | `@Schema` nos DTOs |
| Erro no contrato | schema `ApiError` |
| Verificação | `domain/OpenApiDocumentationTest.java` |

## 4. Checkpoint 1 — dependência

```xml
<dependency>
    <groupId>org.springdoc</groupId>
    <artifactId>springdoc-openapi-starter-webmvc-ui</artifactId>
    <version>3.1.1</version>
</dependency>
```

Sem essa dependência, `/v3/api-docs` retorna 404. Com ela, o contrato é gerado
em tempo de execução a partir dos mapeamentos Spring MVC.

## 5. Checkpoint 2 — observar o contrato gerado

Com a aplicação no ar:

```text
http://localhost:8080/v3/api-docs
http://localhost:8080/swagger-ui/index.html
```

O documento bruto começa com a versão da especificação:

```json
{
  "openapi": "3.1.0",
  "info": {
    "title": "AL Sports API",
    "version": "1.0.0"
  }
}
```

O teste do marco verifica `$.openapi` começando com `3.`, então não depende de
uma versão exata menor.

## 6. Como ler o documento

- `paths`: cada URI e seus métodos HTTP;
- `operationId`/`summary`: descrição curta da operação;
- `parameters`: query, path e header;
- `requestBody`: corpo esperado e schema;
- `responses`: códigos e formatos, incluindo erros;
- `components.schemas`: modelos reutilizáveis, como `ProdutoResponse` e
  `ApiError`.

## 7. Checkpoint 3 — identidade da API

O bean do marco:

```java
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI alsportsOpenAPI() {
        return new OpenAPI()
            .info(new Info()
                .title("AL Sports API")
                .description(
                    "API REST para gerenciamento de produtos, "
                        + "categorias, fornecedores e estoque da AL Sports.")
                .version("1.0.0")
                .contact(new Contact().name("AL Sports")));
    }
}
```

Título e versão são parte do contrato: mudá-los sem necessidade quebra
consumidores que os usam para identificar a API.

## 8. Checkpoint 4 — organizar operações por recurso

Os controllers do marco usam `@Tag` por recurso. O health controller, por
exemplo:

```java
@RestController
@Tag(name = "Saúde", description = "Verificação de disponibilidade da API")
public class HealthController {

    @GetMapping("/api/health")
    @Operation(
        summary = "Verificar disponibilidade da API",
        description = "Retorna OK quando a API está disponível.")
    public String health() {
        return "OK";
    }
}
```

Na Swagger UI, as operações aparecem agrupadas; `springdoc.swagger-ui.tags-sorter=alpha`
define a ordem dos grupos e `operations-sorter=method` a ordem das operações.

## 9. Checkpoint 5 — descrever intenção e respostas

`@Operation` responde "o que esta chamada faz". `@ApiResponse` responde "o que
pode voltar". O marco documentou especialmente as operações com regras de
negócio: criação com código de barras duplicado (409), exclusão de categoria em
uso (409), movimentação de estoque e consulta por ID (404).

Uma descrição curta no controller é mais confiável que uma planilha externa: ela
muda no mesmo commit que o código.

## 10. Checkpoint 6 — documentar DTOs

`@Schema` nos DTOs descreve campos e restrições. Isso importa porque
`ProdutoRequest` e `ProdutoResponse` não são idênticos: o request recebe
`categoriaId` e `fornecedorId`, enquanto o response devolve objetos aninhados.
Documentar os dois separadamente evita que o cliente tente enviar um campo que
só existe na saída.

## 11. Checkpoint 7 — paginação no contrato

A listagem de produtos devolve `PaginaResponse<ProdutoResponse>`, com
`conteudo`, `pagina`, `tamanho`, `totalElementos`, `totalPaginas`, `primeira` e
`ultima`. Os parâmetros `page`, `size` e `sort` aparecem como parâmetros de
consulta; `nome`, `ativo`, `categoriaId`, `fornecedorId`, `quantidadeMinima`,
`quantidadeMaxima` e `abaixoEstoqueMinimo` completam os filtros da Aula 08.

## 12. Checkpoint 8 — erro como parte do contrato

`ApiError` aparece em `components.schemas`. Isso permite que o cliente trate
400, 404 e 409 de forma uniforme. O teste do marco exige explicitamente a
presença de `$.components.schemas.ApiError`: se o schema desaparecer, a suíte
falha.

## 13. Checkpoint 9 — configuração por ambiente

```properties
springdoc.swagger-ui.operations-sorter=method
springdoc.swagger-ui.tags-sorter=alpha
```

No perfil `prod` do marco:

```properties
springdoc.api-docs.enabled=false
springdoc.swagger-ui.enabled=false
```

Em desenvolvimento a documentação fica disponível; em produção, não. A
configuração base do **estado atual** do projeto não contém datasource (alinhada
na Aula 02 da entrega): o datasource vive apenas nos perfis, conforme o README.

## 14. Checkpoint 10 — testar o contrato publicado

```java
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OpenApiDocumentationTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void devePublicarContratoOpenApiComRotasEssenciais() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.openapi", startsWith("3.")))
            .andExpect(jsonPath("$.info.title").value("AL Sports API"))
            .andExpect(jsonPath("$.info.version").value("1.0.0"))
            .andExpect(jsonPath("$.paths['/api/categorias/{id}'].get").exists())
            .andExpect(jsonPath("$.paths['/api/produtos/{id}'].get.summary")
                .value("Buscar produto por ID"))
            .andExpect(jsonPath("$.paths['/api/produtos/{id}/estoque/entradas'].post").exists())
            .andExpect(jsonPath("$.components.schemas.ProdutoResponse").exists())
            .andExpect(jsonPath("$.components.schemas.ApiError").exists());
    }
}
```

Esse é um teste de contrato: ele falha se uma rota essencial for renomeada ou
se um schema desaparecer.

## 15. Laboratório — consumir a API pela Swagger UI

1. subir com `./mvnw spring-boot:run -Dspring-boot.run.profiles=dev`;
2. abrir `/swagger-ui/index.html`;
3. localizar o grupo `Saúde` e executar o health;
4. criar uma categoria e um produto usando apenas os formulários da UI;
5. consultar a lista com filtros e página;
6. provocar um 404 e conferir o corpo `ApiError`;
7. baixar `/v3/api-docs` e conferir os mesmos dados no JSON.

## 16. Diagnóstico orientado por evidências

| Sintoma | Causa provável |
| --- | --- |
| `/v3/api-docs` retorna 404 | dependência ausente ou perfil com documentação desligada |
| Swagger UI abre vazia | documento não publicado ou UI desabilitada |
| Operação aparece sem descrição | faltou `@Operation` |
| Schema ausente | DTO não referenciado em nenhuma operação |
| Teste de contrato falha após renomear rota | contrato mudou sem atualizar o teste (ou vice-versa) |
| Produção mostra documentação | propriedades de desabilitação não aplicadas |

## 17. Segurança e publicação consciente

Documentar a API é útil, mas expõe superfície. Decida por perfil o que é
público; não publicar documentação em produção é uma escolha legítima e foi a
adotada no marco. Nunca coloque segredos em descrições, exemplos ou esquemas.

## 18. Atividade orientada

1. Adicione o springdoc ao seu projeto.
2. Configure título, descrição e versão com um bean `OpenAPI`.
3. Descreva cada controller com `@Tag` e cada operação principal com
   `@Operation`.
4. Documente DTOs de entrada e saída com `@Schema`.
5. Escreva um teste que valide título, versão, duas rotas e um schema de erro.
6. Desabilite documentação no perfil de produção.

## 19. Questões de revisão

1. Por que o documento gerado é mais confiável que documentação manual?
2. O que difere OpenAPI de Swagger UI?
3. O que o teste de contrato prova que um teste de controller não prova?
4. Por que desabilitar a UI em produção?
5. Como você evita que um cliente envie um campo que só existe no response?

## 20. Checklist e ponto de quebra

- [ ] Dependência springdoc adicionada.
- [ ] Bean `OpenAPI` com título e versão corretos.
- [ ] Controllers e operações descritos.
- [ ] DTOs e erros no documento.
- [ ] `/v3/api-docs` e Swagger UI funcionando em `dev`.
- [ ] Documentação desabilitada em `prod`.
- [ ] Teste de contrato passando.

Você concluiu a aula quando o documento OpenAPI descreve a API que o código
realmente expõe e quando um teste falha se essa correspondência se perder.

## Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-09-openapi` |
| Commit | `4ac1f74f1adba69096691f627b7b0a3e16b7577c` |
| Arquivos rastreados | 71 |
| Arquivos Java | 46 |
| Testes (`@Test`) | 62 |
| ChangeSets no total | 22 |
| Dependência | `springdoc-openapi-starter-webmvc-ui` 3.1.1 |
| Título da API | `AL Sports API` |
| Versão da API | `1.0.0` |

### Comandos de verificação

```bash
git show aula-09-openapi:src/main/java/com/curso/alsports/config/OpenApiConfig.java
git show aula-09-openapi:src/test/java/com/curso/alsports/domain/OpenApiDocumentationTest.java
git diff --stat aula-08-crud-filtros-paginacao aula-09-openapi
```

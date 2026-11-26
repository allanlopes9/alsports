# Aula 10 — Pessoas, clientes, colaboradores, fornecedores e vendas

## Apresentação

Esta aula amplia o domínio do AL Sports além do catálogo de produtos. O marco
`aula-10-vendas` introduz pessoas e seus papéis, colaboradores com funções,
vendas com itens e quantidade fracionada. É o maior salto do curso: 123 arquivos
rastreados, 96 arquivos Java, 158 testes e 36 changeSets.

O marco também registra uma decisão de modelagem importante: cliente e
colaborador são **papéis** associados a uma pessoa por `@OneToOne`. A mesma
pessoa pode ser cliente e colaborador — o que é verificado por um teste de
integração específico.

## Problema orientador

Como representar uma pessoa que acumula papéis diferentes sem duplicar dados,
como preservar o preço histórico de um item vendido e como permitir quantidades
fracionadas sem perder integridade no banco?

## Resultados de aprendizagem

- distinguir identidade, papel, função e permissão;
- modelar papéis com `@OneToOne` em vez de herança automática;
- validar CPF e CNPJ por dígitos verificadores;
- usar Bean Validation customizado (`@CpfValido`, `@CnpjValido`);
- projetar `Venda` e `ItemVenda` com preço histórico;
- migrar quantidades de `INTEGER` para `NUMERIC(18,3)` com rollback protegido;
- ler os cenários de integração que cobrem o fluxo completo de venda.

## Pré-requisitos

- Aula 09 com API, erros padronizados e contrato OpenAPI.
- Noções de relacionamento `@OneToOne` e `@OneToMany`.
- PostgreSQL com os 22 changeSets anteriores aplicados.

## 1. Ler o domínio antes de escolher classes

O AL Sports precisa responder:

- quem é a pessoa, independentemente do papel? → `Pessoa`;
- quem compra? → `Cliente`;
- quem vende ou movimenta estoque? → `Colaborador`;
- de quem compramos? → `Fornecedor`;
- o que foi vendido, por quanto e quando? → `Venda` e `ItemVenda`.

Separação de papéis evita duplicar nome, e-mail e CPF em duas tabelas e permite
que a mesma pessoa exerça mais de um papel.

## 2. Herança: conceito, utilidade e risco

Herança é uma forma de reaproveitar estrutura, mas impõe uma hierarquia fixa.
Se uma pessoa pode ser cliente **e** colaborador ao mesmo tempo, uma hierarquia
exclusiva (`Cliente extends Pessoa` **ou** `Colaborador extends Pessoa`) seria
incorreta.

O marco escolhe composição: `Pessoa` guarda os dados comuns; `Cliente` e
`Colaborador` têm `@OneToOne` para `Pessoa` e acrescentam dados específicos.
O teste `devePermitirQueUmaMesmaPessoaSejaClienteEColaborador` registra essa
decisão como comportamento executável.

## 3. Identidade, papel, função e permissão

| Conceito | Representação no marco |
| --- | --- |
| Identidade | `Pessoa` com `id`, `cpf`, `email` |
| Papel | `Cliente` e `Colaborador` |
| Função | `FuncaoColaborador` (`VENDEDOR`, `ESTOQUISTA`, `GERENTE`, `ADMINISTRATIVO`) |
| Regra de função | `podeRealizarVenda()` — apenas `VENDEDOR` e `GERENTE` |

Função não é sinônimo de permissão de acesso; segurança aparece nas aulas
seguintes. Aqui ela é apenas uma regra de negócio.

## 4. CPF e CNPJ: formato não basta

`DocumentoFiscal` implementa validação matemática: 11 dígitos para CPF, 14 para
CNPJ, cálculo dos dois dígitos verificadores e rejeição de sequências repetidas.
A classe declara explicitamente que isso **não** comprova existência ou
titularidade do documento.

```java
public static boolean cpfValido(String cpf) {
    if (cpf == null || !cpf.matches("\\d{11}") || digitosRepetidos(cpf)) {
        return false;
    }
    int primeiro = calcularDigito(cpf.substring(0, 9), 10);
    int segundo = calcularDigito(cpf.substring(0, 9) + primeiro, 11);
    return cpf.equals(cpf.substring(0, 9) + primeiro + segundo);
}
```

## 5. Mapeamento teoria–prática

| Conceito | Onde aparece no marco |
| --- | --- |
| Validação de documento | `domain/DocumentoFiscal`, `validation/Cpf*`, `Cnpj*` |
| Pessoa e papéis | `model/Pessoa`, `Cliente`, `Colaborador` |
| Venda | `model/Venda`, `ItemVenda`, `StatusVenda` |
| Regra de quantidade | `validation/QuantidadeValidator` |
| Persistência | `005-pessoas-clientes-vendas.yaml`, `007-quantidade-decimal.yaml` |
| API | controllers `/api/pessoas`, `/api/clientes`, `/api/colaboradores`, `/api/vendas` |
| Evidência | `Aula10IntegracaoTests` e testes de domínio |

## 6. Passo 1 — validador fiscal no domínio

A regra fica em `domain`, sem dependência de framework. Assim ela pode ser
testada isoladamente e reutilizada pela camada web.

## 7. Passo 2 — reutilizar no Bean Validation

As anotações `@CpfValido` e `@CnpjValido` ligam os validators ao DTO:

```java
@CpfValido
private String cpf;
```

O mesmo princípio vale para as anotações de quantidade, que normalizam e
validam o valor fracionado antes de chegar ao service.

## 8. Passo 3 — modelar `Pessoa`, `Cliente` e `Colaborador`

```java
@Entity
@Table(
        name = "pessoa",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_pessoa_cpf",
                columnNames = "cpf"))
public class Pessoa {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 150)
    private String nome;

    @Column(nullable = false, length = 180)
    private String email;

    @Column(nullable = false, length = 11)
    private String cpf;

    @Column(name = "data_cadastro", nullable = false)
    private LocalDate dataCadastro;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    private static String normalizarEmail(String email) { ... }
    private static String validarCpf(String cpf) { ... }
}
```

`Cliente` e `Colaborador` usam `@OneToOne(fetch = FetchType.LAZY,
optional = false)` com `@JoinColumn` e constraints de unicidade
(`uk_cliente_pessoa`, `uk_colaborador_pessoa`, `uk_colaborador_matricula`).

## 9. Passo 4 — modelar `Venda` e `ItemVenda`

```java
@Entity
@Table(name = "venda")
public class Venda {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Cliente cliente;
    private Colaborador vendedor;

    @Column(name = "data_venda", nullable = false)
    private LocalDateTime dataVenda;

    @Enumerated(EnumType.STRING)
    private StatusVenda status;

    private List<ItemVenda> itens = new ArrayList<>();
}
```

`StatusVenda` é `ABERTA`, `FINALIZADA` ou `CANCELADA`. `ItemVenda` guarda:

- `produto` (relação com o catálogo);
- `quantidade` com `precision = 18, scale = 3`;
- `valorUnitario` com o preço no momento da venda.

Guardar `valorUnitario` é essencial: mudar o preço do produto depois não pode
alterar o valor de uma venda passada.

## 10. Passo 5 — migração 005

`005-pessoas-clientes-vendas.yaml` contém doze changeSets:

| ids | finalidade |
| --- | --- |
| `005-01` a `005-04` | cria `pessoa`, único CPF, único e-mail normalizado e checks |
| `005-05` a `005-06` | cria `cliente`, com pessoa única e exclusão protegida |
| `005-07` a `005-08` | cria `colaborador`, com matrícula única e função válida |
| `005-09` a `005-10` | cria `venda`, com participantes e status válido |
| `005-11` a `005-12` | cria `item_venda`, com produto único por venda e valores válidos |

Tabelas envolvidas: `pessoa`, `cliente`, `colaborador`, `venda`, `item_venda`.

## 11. Passo 6 — migração 007 e quantidade fracionada

`007-quantidade-decimal.yaml` tem dois changeSets:

| id | mudança |
| --- | --- |
| `007-01-quantidade-decimal-produto` | `produto.quantidade` de `INTEGER` para `NUMERIC(18,3)` |
| `007-02-quantidade-decimal-item-venda` | `item_venda.quantidade` para `NUMERIC(18,3)` |

Cada um remove a constraint antiga, converte a coluna com
`USING quantidade::NUMERIC(18,3)` e recria o check `quantidade >= 0`. O rollback
é protegido: se houver quantidade fracionada, ele é bloqueado para não truncar
dados. Os testes `deveBloquearRollbackQuandoHouverQuantidadeFracionada` e
`deveBloquearRollbackDeItemVendaQuandoHouverQuantidadeFracionada` verificam isso.

`QuantidadeValidator` completa a regra em Java:

```java
if (normalizada.signum() <= 0) { ... }                  // quantidade de item
if (quantidade.scale() > ESCALA) { ... }                // no máximo 3 casas
return quantidade.setScale(ESCALA, RoundingMode.UNNECESSARY);
```

`RoundingMode.UNNECESSARY` recusa arredondamento silencioso: `1.5001` é
inválido, `1.500` é válido.

## 12. Passo 7 — repositories e services

Novos repositories: `PessoaRepository`, `ClienteRepository`,
`ColaboradorRepository`, `VendaRepository` e `VendaSpecification`.
`VendaService` concentra as transações:

```java
@Transactional public Venda cadastrar(Long clienteId, Long vendedorId)
@Transactional(readOnly = true) public Venda buscarPorId(Long id)
@Transactional public Venda adicionarItem(...)
@Transactional public Venda removerItem(Long vendaId, Long itemId)
@Transactional public Venda finalizar(Long id)
@Transactional public Venda cancelar(Long id)
```

Há validação de participantes (o colaborador precisa poder realizar venda), de
período e de campos de ordenação na listagem.

## 13. Passo 8 — API REST

Os prefixos do marco, conferidos nos controllers:

```text
/api/pessoas        /api/clientes       /api/colaboradores
/api/fornecedores   /api/produtos       /api/vendas
```

Operações de venda:

| Método | Rota |
| --- | --- |
| `POST` | `/api/vendas` |
| `GET` | `/api/vendas` (resumo paginado) |
| `GET` | `/api/vendas/{id}` |
| `POST` | `/api/vendas/{id}/itens` |
| `DELETE` | `/api/vendas/{vendaId}/itens/{itemId}` |
| `POST` | `/api/vendas/{id}/finalizacao` |
| `POST` | `/api/vendas/{id}/cancelamento` |

DTOs novos incluem `PessoaRequest/Response`, `ClienteRequest/Response`,
`ColaboradorRequest/Response`, `VendaRequest/Response`,
`VendaResumoResponse`, `ItemVendaRequest/Response` e seus mapeadores.

## 14. Passo 9 — cenário completo

1. criar pessoa com CPF válido;
2. associar papel de cliente e/ou colaborador;
3. cadastrar produto com fornecedor;
4. abrir venda para o cliente com vendedor hábil;
5. adicionar item com quantidade `1.500`;
6. conferir subtotal e total com o preço histórico;
7. finalizar a venda e verificar a baixa fracionada no estoque;
8. tentar quantidade `1.0001` e conferir `400`.

## 15. Passo 10 — testes

O marco tem 158 testes. `Aula10IntegracaoTests` cobre, entre outros:

- `liquibaseDeveCriarTabelasEContraintsDaAula10`;
- `devePermitirQueUmaMesmaPessoaSejaClienteEColaborador`;
- `devePersistirPessoaClienteColaboradorEVenda`;
- `deveFiltrarEPaginarVendas`;
- `deveRetornar400ComCpfInvalido` e `deveRetornar409QuandoCpfForDuplicado`;
- `deveExecutarFluxoCompletoDeVendaPelaApi`;
- `deveExecutarVendaFracionadaPelaApi`;
- `deveRetornar400ParaQuantidadesInvalidasNaVenda`;
- `deveDesfazerBaixaFracionadaQuandoSaldoForInsuficiente`;
- `devePreservarPrecoHistoricoComQuantidadeFracionada`;
- `devePersistirQuantidadesComoNumeric18Escala3`;
- `deveRetornar409AoExcluirProdutoVendido`.

Há ainda testes de domínio (`PessoaTest`, `VendaTest`, `ProdutoTest`,
`DocumentoFiscalTest`), de validação (`QuantidadeValidatorTest`) e o teste de
contrato OpenAPI atualizado.

## 16. Postman e contrato executável

A coleção do marco permanece `docs/postman/AL-Sports-Aula-07.postman_collection.json`;
os cenários de vendas são exercitados sobretudo pelos testes automatizados. Na
entrega final do curso, a coleção é consolidada em
`docs/postman/AL-Sports-Aula-17.postman_collection.json`.

## 17. Ligação com a segurança futura

Papel de negócio e perfil de acesso são conceitos diferentes. Um colaborador com
função `VENDEDOR` pode realizar venda; isso não significa que ele possa
administrar contas. A autenticação e a autorização com JWT chegam nas aulas 12 a
14, sem alterar as regras de domínio definidas aqui.

## 18. Diagnóstico orientado por evidências

| Sintoma | Causa provável |
| --- | --- |
| CPF válido recusado | dígitos verificadores ou formato de 11 caracteres |
| CPF repetido aceito | constraint `uk_pessoa_cpf` não aplicada |
| `400` em `1.5001` | escala maior que 3, rejeitada por `UNNECESSARY` |
| Baixa de estoque não desfeita | baixa fora da transação da venda |
| Preço antigo alterado | service usou preço atual em vez de `valorUnitario` |
| Rollback da migração 007 falha | existem quantidades fracionadas no banco |
| Exclusão de produto vendido permitida | checagem de `item_venda` ausente |
| Colaborador sem função abre venda | `validarParticipantes` não foi chamado |

## 19. Segurança e qualidade

- validação matemática de documento não comprova titularidade;
- rollback de migração protege dados fracionados;
- exclusões que quebram histórico viram 409;
- nenhuma credencial é versionada;
- cada regra de negócio relevante tem teste automatizado.

## 20. Transferência para o tema do estudante

Adapte a ideia de pessoa/papel ao seu domínio. Mesmo que não existam vendas,
pergunte: quais entidades representam identidade, quais representam papéis e
qual dado precisa ser histórico (preço, data, responsável)?

## 21. Atividade orientada

1. Implemente `DocumentoFiscal` com validação de dígitos e testes.
2. Modele identidade e papéis no seu domínio, com `@OneToOne`.
3. Crie um agregado com itens e preço histórico.
4. Escreva a migração com rollback protegido.
5. Implemente um fluxo completo pela API e um teste de quantidade inválida.

## 22. Questões de revisão

1. Por que papéis com `@OneToOne` em vez de herança?
2. Por que guardar `valorUnitario` no item da venda?
3. O que `RoundingMode.UNNECESSARY` evita?
4. Por que o rollback da migração 007 é bloqueado?
5. Diferença entre função de negócio e perfil de acesso?

## 23. Checklist e ponto de quebra

- [ ] `Pessoa`, `Cliente`, `Colaborador` e papéis funcionando.
- [ ] CPF/CNPJ validados por dígitos verificadores.
- [ ] `Venda` e `ItemVenda` com preço histórico.
- [ ] 14 changeSets novos aplicados (005 e 007).
- [ ] Quantidade `NUMERIC(18,3)` com rollback protegido.
- [ ] 158 testes do marco executados com sucesso.

Você concluiu a aula quando o fluxo de venda fracionada passa do DTO ao banco e
de volta à resposta sem perder precisão, e quando uma quantidade com quatro
casas decimais é recusada.

## Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-10-vendas` |
| Commit | `6f7eeb54cd16ff7865df2fe38b9ce063741d52b6` |
| Arquivos rastreados | 123 |
| Arquivos Java | 96 |
| Testes (`@Test`) | 158 |
| ChangeSets no total | 36 (22 anteriores + 12 + 2) |
| Precisão da quantidade | `NUMERIC(18,3)` |
| Prefixos REST | 7 recursos |

### Comandos de verificação

```bash
git show aula-10-vendas:src/main/resources/db/changelog/changes/005-pessoas-clientes-vendas.yaml
git show aula-10-vendas:src/main/java/com/curso/alsports/model/Venda.java
git show aula-10-vendas:src/test/java/com/curso/alsports/Aula10IntegracaoTests.java
```

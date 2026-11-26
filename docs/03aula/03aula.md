# Aula 03 — Modelagem de domínio com Java puro

## Apresentação da aula

Esta aula introduz a modelagem do domínio antes de qualquer persistência. No
marco `aula-03-dominio`, o AL Sports ganha duas classes Java em
`com.curso.alsports.model`: `CategoriaProduto` e `Produto`. O documento do tema é
ampliado para descrever atributos e relacionamento.

O snapshot é fiel ao estágio inicial: as classes são POJOs com getters e
setters, sem anotações JPA e sem regras de negócio sofisticadas. A evolução
dessas classes acontece nas aulas seguintes — e é registrada nos respectivos
marcos, não antecipada aqui.

## Problema orientador

Como representar, em Java puro, os conceitos "categoria de produto" e
"produto" de modo que a aplicação consiga descrever o domínio sem depender de
banco, framework ou API?

## Resultados de aprendizagem

- diferenciar domínio, modelo de domínio e persistência;
- distinguir classe, objeto, estado e comportamento;
- reconhecer entidade, identidade e objeto de valor;
- aplicar encapsulamento e invariantes;
- usar `BigDecimal` para valores monetários e `LocalDate` para datas;
- ler o modelo do AL Sports no marco da Aula 03.

## Pré-requisitos

- JDK 21 e projeto da Aula 02 funcionando.
- Noções de classe, campo, construtor e método.

## 1. O que é domínio

Domínio é o conjunto de conceitos e regras do problema que o software resolve.
Na AL Sports, o domínio inclui produto, categoria, estoque e, mais adiante,
vendas e contas de acesso. O **modelo de domínio** é a representação desses
conceitos em código.

Manter o modelo separado da persistência permite discutir regras sem falar de
tabelas, colunas ou anotações.

## 2. Classe, objeto, estado e comportamento

Uma classe é uma descrição; um objeto é uma instância com estado. Campos
guardam o estado; métodos descrevem comportamento. No marco desta aula, o
comportamento é limitado a getters e setters — o que é adequado para um primeiro
contato com a modelagem, mas ainda não garante invariantes.

## 3. Entidade, identidade e objeto de valor

Uma **entidade** tem identidade que persiste ao longo do tempo. `Produto` e
`CategoriaProduto` são entidades: cada uma tem `id`. Um **objeto de valor** é
definido pelos seus atributos, não por um identificador. Valores monetários e
datas são tratados como valores.

## 4. Encapsulamento e invariantes

Encapsulamento significa controlar o acesso ao estado interno. Uma invariante
é uma condição que deve ser verdadeira durante toda a vida do objeto — por
exemplo, "quantidade não pode ser negativa". No marco da Aula 03, essa regra
ainda não é aplicada; ela aparece com a evolução do modelo.

## 5. Construtores e criação válida

Um construtor pode exigir os dados mínimos para criar um objeto válido. Isso
evita objetos incompletos. O snapshot desta aula usa o construtor padrão
implícito, o que será revisado quando as regras de negócio forem introduzidas.

## 6. Associação e cardinalidade

Uma associação liga objetos. No modelo do AL Sports, uma categoria agrupa
vários produtos e cada produto pertence a uma categoria. No marco da Aula 03,
isso aparece como o campo `categoria` em `Produto`, do tipo
`CategoriaProduto`.

## 7. `enum` e conjunto finito de estados

Quando um atributo tem conjunto finito e nomeado de valores, `enum` é mais
seguro que strings livres. O AL Sports usa `Status` em marcos posteriores;
nesta aula o campo `ativo` é `Boolean`.

## 8. Precisão decimal e `BigDecimal`

`double` e `float` são binários e não representam exatamente valores decimais
como `0,1`. Para preço e quantidade, use `BigDecimal`. A escala define quantas
casas decimais são consideradas; `38.7` e `38.70` podem ser diferentes em
operações de comparação se a escala não for normalizada.

## 9. Datas com `LocalDate`

`LocalDate` representa uma data sem fuso horário e sem hora. É adequado para
`dataCadastro` de um produto. Representações com hora e fuso são tratadas
quando o domínio realmente precisar delas.

## 10. Teste unitário como especificação executável

Um teste unitário documenta um comportamento esperado e o verifica
automaticamente. Mesmo com uma suíte pequena, escrever a expectativa antes da
implementação força uma pergunta útil: "que regra exatamente eu quero?".

> **Divergência histórica registrada:** o marco `aula-03-dominio` contém apenas
> o teste de carregamento de contexto (`contextLoads`). Os testes unitários
> dedicados de domínio não existem nesse snapshot. A teoria é apresentada aqui,
> mas nenhum número de teste de domínio é inventado para este marco.

## 11. Mapeamento entre teoria e prática

| Conceito | Onde aparece no marco |
| --- | --- |
| Entidade | `CategoriaProduto`, `Produto` |
| Identidade | campo `id` (`Long`) |
| Estado | campos `nome`, `quantidade`, `preco`, `ativo` |
| Objeto de valor | `BigDecimal`, `LocalDate` |
| Associação | `Produto.categoria` |
| Persistência | ainda ausente — entra na Aula 04 |

## 12. Estrutura construída

```text
src/main/java/com/curso/alsports/model/CategoriaProduto.java
src/main/java/com/curso/alsports/model/Produto.java
docs/tema-do-projeto.md
```

## 13. Implementando `CategoriaProduto`

```java
package com.curso.alsports.model;

public class CategoriaProduto {

    private Long id;
    private String nome;
    private Boolean ativo;

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getNome() { return nome; }
    public void setNome(String nome) { this.nome = nome; }

    public Boolean getAtivo() { return ativo; }
    public void setAtivo(Boolean ativo) { this.ativo = ativo; }
}
```

A classe representa a entidade de classificação: identidade, nome e situação
ativa/inativa.

## 14. Implementando `Produto`

```java
package com.curso.alsports.model;

import java.math.BigDecimal;
import java.time.LocalDate;

public class Produto {

    private Long id;
    private String nome;
    private Integer quantidade;
    private BigDecimal preco;
    private LocalDate dataCadastro;
    private Boolean ativo;
    private CategoriaProduto categoria;

    // getters e setters para todos os campos
}
```

A quantidade ainda é `Integer` neste marco. A precisão fracionada e as
validações de sinal aparecem em aulas posteriores. O campo `categoria` é a
associação com a entidade de classificação.

## 15. Decisão sobre `equals` e `hashCode`

Em entidades persistentes, igualdade costuma ser definida por identidade, não
por todos os campos. Implementar `equals` com base em atributos mutáveis pode
fazer um objeto mudar de "igualdade" durante a execução. O marco atual não
declara `equals` ou `hashCode`; a decisão será retomada quando as entidades
forem mapeadas.

## 16. Executando os testes do marco

```powershell
.\mvnw.cmd clean test
```

Esperado: o teste `contextLoads` passa. Ele prova que o contexto Spring sobe
com as classes do pacote `com.curso.alsports`, mas não valida regras de domínio.

## 17. Aplicando ao tema do estudante

Substitua `Produto` e `CategoriaProduto` pelas entidades do seu tema, mantendo
a mesma pergunta: quais conceitos existem, quais são identificados por `id`,
quais são apenas valores e que associações são obrigatórias?

## 18. Atividade orientada

**Parte A — leitura do modelo.** Identifique campos, tipos e associação nas
duas classes do marco.

**Parte B — experimento controlado.** Crie instâncias em um teste descartável
e observe o estado dos objetos.

**Parte C — implementação temática.** Modele as entidades do seu projeto em
Java puro, sem anotações de persistência.

**Entregáveis:** classes no pacote de domínio e um parágrafo explicando as
invariantes que você pretende aplicar nas próximas aulas.

## 19. Problemas frequentes e diagnóstico

| Sintoma | Causa provável |
| --- | --- |
| `Cannot resolve symbol BigDecimal` | `import java.math.BigDecimal;` ausente |
| `Cannot resolve symbol LocalDate` | `import java.time.LocalDate;` ausente |
| Resultado decimal inesperado | uso de `double` no lugar de `BigDecimal` |
| Comparação de escala diferente | `38.7` versus `38.70` |
| Teste unitário inicia o Spring | uso de `@SpringBootTest` para um teste de domínio |
| `Tests run: 0` | classe ou método não segue o padrão do JUnit Jupiter |
| `NullPointerException` na validação | objeto associado não inicializado |

## 20. Questões de revisão

1. Por que separar modelo de domínio e persistência?
2. O que diferencia uma entidade de um objeto de valor?
3. Por que `BigDecimal` é preferível a `double` para preço?
4. O que o teste `contextLoads` prova — e o que ele não prova?
5. Por que uma invariante não pode ficar apenas na documentação?

## Checklist do estudante

- [ ] `CategoriaProduto` e `Produto` no pacote `model`.
- [ ] Tipos `BigDecimal` e `LocalDate` importados corretamente.
- [ ] Associação `Produto.categoria` presente.
- [ ] `clean test` concluído com sucesso.
- [ ] Nenhuma anotação JPA adicionada nesta aula.

## Ponto de quebra da Aula 03

Você concluiu esta aula quando consegue explicar o modelo do AL Sports sem
mencionar tabelas, colunas ou controllers, e quando o marco compila e passa no
teste de contexto.

### Comandos de verificação

```bash
git show aula-03-dominio:src/main/java/com/curso/alsports/model/Produto.java
git show aula-03-dominio:src/main/java/com/curso/alsports/model/CategoriaProduto.java
./mvnw clean test
```

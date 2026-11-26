# Aula 11 — Concorrência de estoque, isolamento transacional e locking

## Apresentação e escopo

Esta aula transforma uma correção local — "a venda inteira desfaz se um item
falha" — em uma garantia de concorrência: duas requisições que disputam o mesmo
saldo não podem confirmar vendas acima do estoque. A solução é construída dentro
da transação, no banco de dados, sem locks em memória e sem alteração de schema.

O escopo é estritamente a finalização de vendas e as movimentações manuais de
estoque. Consultas, listagens e alterações de preço ou descrição continuam sem
bloqueio. Segurança com JWT, reserva de estoque na abertura da venda, retry
automático e `@Version` pertencem a outras aulas ou ficam fora deste material.

## Resultados de aprendizagem

Ao concluir a aula, você deve ser capaz de:

- explicar por que atomicidade não implica isolamento;
- descrever os quatro níveis de isolamento e os fenômenos que cada um evita;
- explicar como o MVCC do PostgreSQL permite leitura sem bloqueio de escrita;
- comparar locking otimista e pessimista e justificar a escolha do AL Sports;
- reconhecer um deadlock e explicar por que a ordem de aquisição é determinística;
- localizar no código o ponto exato em que o lock é adquirido;
- demonstrar, com transações reais, que o saldo nunca fica negativo.

## Pré-requisitos

- Aula 10 concluída, com `Venda`, `ItemVenda` e baixa fracionada funcionando.
- PostgreSQL 16 em execução e banco `alsports_test` com as migrações aplicadas.
- Variáveis `DB_TEST_URL`, `DB_TEST_USERNAME` e `DB_TEST_PASSWORD` disponíveis.
- Entendimento de `@Transactional`, `EntityManager` e `ExecutorService`.

## Problema

Na Aula 10, a finalização de uma venda passou a executar em uma única transação. Se um item não possui saldo, todas as baixas são desfeitas. Isso impede uma venda parcialmente finalizada, mas não impede que duas requisições leiam o mesmo saldo antes de qualquer gravação.

Exemplo: um produto possui `5.000` unidades e duas vendas tentam finalizar `4.000` unidades cada. Sem coordenação, as duas transações podem ler o saldo `5.000`, concluir que existe estoque suficiente e confirmar `8.000` unidades.

A Aula 11 resolve esse cenário com bloqueio pessimista de escrita no banco de dados.

## Conceitos

- **Condição de corrida**: duas transações leem o mesmo dado antes que a primeira grave sua alteração.
- **MVCC**: no PostgreSQL, cada transação enxerga um instantâneo consistente dos dados; leituras não bloqueiam gravações.
- **Isolamento transacional**: define quais alterações de uma transação concorrente são visíveis para outra.
- **Bloqueio otimista**: detecta o conflito no momento da gravação, normalmente com versão do registro.
- **Bloqueio pessimista**: impede o acesso concorrente ao registro antes da alteração.
- **Deadlock**: duas transações aguardam recursos mantidos uma pela outra.

## Fundamentos — ACID: atomicidade não é isolamento

ACID é um conjunto de quatro garantias, não um sinônimo de "transação segura".

| Propriedade | Pergunta que ela responde | Onde aparece na Aula 11 |
| --- | --- | --- |
| **Atomicidade** | A operação termina inteira ou não termina? | Se o segundo item não tem saldo, a baixa do primeiro é desfeita. |
| **Consistência** | As regras do domínio continuam válidas no fim? | `retirarEstoque` não deixa saldo negativo; a venda só vira `FINALIZADA` se todos os itens passam. |
| **Isolamento** | O que uma transação enxerga das outras enquanto executa? | É aqui que duas leituras do mesmo saldo podem gerar um resultado errado. |
| **Durabilidade** | O que foi confirmado sobrevive a uma falha? | Garantida pelo banco após o commit; não é alterada pelo código desta aula. |

O erro conceitual mais comum é acreditar que atomicidade resolve a condição de
corrida. Ela resolve **metade** do problema: garante que não haverá venda
parcialmente finalizada. Não garante que duas transações não leiam o mesmo saldo
`5.000` antes de qualquer gravação. Para isso é preciso isolamento ou bloqueio
explícito.

## Isolamento transacional no PostgreSQL

O padrão do PostgreSQL é `READ COMMITTED`. Cada instrução enxerga os dados
confirmados até o início **daquela instrução**; duas instruções na mesma
transação podem ver estados diferentes.

| Nível | Leitura suja | Leitura não repetível | Linha fantasma | Escrita fantasma (`write skew`) |
| --- | --- | --- | --- | --- |
| `READ UNCOMMITTED` | — | — | — | — |
| `READ COMMITTED` (padrão) | evita | permite | permite | permite |
| `REPEATABLE READ` | evita | evita | evita | permite |
| `SERIALIZABLE` | evita | evita | evita | evita |

Observações específicas do PostgreSQL:

- `READ UNCOMMITTED` é aceito, mas tratado como `READ COMMITTED`;
- `REPEATABLE READ` usa snapshot da transação e detecta conflito de atualização
  (não falha silenciosamente como em outros bancos);
- `SERIALIZABLE` usa predicate locks e pode abortar uma transação com erro de
  serialização, exigindo retry — justamente o que esta aula decide **não** fazer
  de forma cega.

Mesmo em `SERIALIZABLE`, o bloqueio explícito continua útil porque ele torna a
intenção visível no código e falha rápido, em vez de depender de abort no commit.
O AL Sports não muda o nível de isolamento: ele usa o padrão e adquire
`PESSIMISTIC_WRITE` nas operações que alteram saldo.

## MVCC no PostgreSQL

MVCC (*Multi-Version Concurrency Control*) mantém versões das tuplas em vez de
substituí-las. Cada versão carrega metadados de transação (`xmin`, `xmax`), e
cada transação consulta um *snapshot* para decidir qual versão é visível.

Consequências práticas:

1. **Leitores não bloqueiam escritores e escritores não bloqueiam leitores.**
   Uma consulta ao saldo não impede que outra transação o altere.
2. **A leitura enxerga um snapshot, não o estado mais recente.** É por isso que
   `buscarEntidade` seguido de `retirarEstoque` pode operar sobre um saldo
   defasado.
3. **Versões antigas são removidas por `VACUUM`.** Transações longas mantêm
   versões antigas vivas e aumentam o consumo de disco.
4. **`FOR UPDATE` muda o comportamento.** Ao adquirir `PESSIMISTIC_WRITE`, a
   transação bloqueia a linha e a segunda transação espera; quando a primeira
   confirma, a segunda reavalia com o saldo atualizado.

O `refresh` com `PESSIMISTIC_WRITE` usado no AL Sports existe exatamente para
transformar o snapshot em leitura da versão mais recente **e** impedir que outra
transação altere a mesma linha até o commit.

## Locking otimista e pessimista

| Aspecto | Otimista | Pessimista |
| --- | --- | --- |
| Ideia | "provavelmente não haverá conflito; detecto no fim" | "assumo conflito; bloqueio antes de alterar" |
| Mecanismo típico | coluna `@Version`, `UPDATE ... WHERE versao = ?` | `SELECT ... FOR UPDATE` |
| Quando falha | no commit, ao encontrar versão diferente | na aquisição do lock (espera) |
| Custo | baixo quando conflito é raro | espera e retenção de lock |
| Adequado para | edição de cadastro, poucos conflitos | saldo, estoque, sequência crítica |
| Status no AL Sports | fora do escopo desta aula (sem `@Version`) | adotado em baixas e movimentações |

### Decisão do curso

Estoque é recurso escasso e conflito é esperado no fechamento de uma venda. Uma
falha no commit com `@Version` obrigaria o cliente a repetir toda a operação;
o bloqueio pessimista serializa a disputa e produz um resultado determinístico:
uma venda confirma, a outra falha com saldo insuficiente. Por isso o marco usa
`entityManager.refresh(produto, LockModeType.PESSIMISTIC_WRITE)`.

## Deadlock e ordem de aquisição

Um deadlock ocorre quando a transação A mantém o produto 1 e espera o produto
2, enquanto a transação B mantém o produto 2 e espera o produto 1. O PostgreSQL
detecta o ciclo no grafo de espera e aborta uma das transações.

A defesa adotada aqui é **ordenação determinística**:

```text
itens da venda (ordem do cliente)
        ↓ sorted(Comparator.comparing(item -> item.getProduto().getId()))
produto 1 → produto 2 → produto 3
        ↓
todas as transações adquirem PESSIMISTIC_WRITE na mesma ordem
```

Se duas vendas contêm os mesmos produtos em ordens opostas, ambas começam pelo
menor `id`. Uma espera a outra, mas não há ciclo. O teste
`deveProcessarProdutosEmOrdemCrescenteSemDeadlock` registra esse comportamento.

A ordenação elimina a causa evitável, mas não substitui o mecanismo do banco:
deadlocks ainda podem surgir de outros recursos e exigem tratamento no cliente.
O projeto não implementa retry automático — ver a seção "Fora do escopo".

## Mapeamento teoria–prática

| Conceito | Trecho do AL Sports |
| --- | --- |
| Atomicidade | `@Transactional` em `VendaService.finalizar` |
| Isolamento padrão | PostgreSQL `READ COMMITTED`, sem alteração de nível |
| MVCC / snapshot | `buscarEntidade` lê uma versão que pode estar defasada |
| Lock pessimista | `entityManager.refresh(..., LockModeType.PESSIMISTIC_WRITE)` |
| Ordem de aquisição | `sorted(Comparator.comparing(id do produto))` |
| Regra de domínio | `Produto.retirarEstoque` rejeita saldo insuficiente |
| Concorrência real | `Aula11ConcorrenciaTests`, sem `@Transactional` de classe |
| Observação fora da transação | `JdbcTemplate` conferindo saldo e status |
| Ausência de mudança de schema | `db.changelog-master.yaml` intacto |

## Implementação

### Finalização de venda

`VendaService.finalizar` mantém `@Transactional`, ordena os itens por `produto.id` crescente e adquire `PESSIMISTIC_WRITE` antes de validar o produto e baixar o estoque:

```java
@Transactional
public Venda finalizar(Long id) {
    Venda venda = buscarEntidade(id);

    validarParticipantes(venda.getCliente(), venda.getVendedor());

    List<ItemVenda> itensOrdenados = venda.getItens().stream()
            .sorted(Comparator.comparing(
                    item -> item.getProduto().getId()))
            .toList();

    for (ItemVenda item : itensOrdenados) {
        Produto produto = item.getProduto();

        entityManager.refresh(
                produto,
                LockModeType.PESSIMISTIC_WRITE);

        if (!Boolean.TRUE.equals(produto.getAtivo())) {
            throw new IllegalArgumentException(
                    "Todos os produtos da venda devem estar ativos");
        }

        produto.retirarEstoque(item.getQuantidade());
    }

    venda.finalizar();

    return repository.saveAndFlush(venda);
}
```

Pontos importantes:

1. O `refresh` com `PESSIMISTIC_WRITE` recarrega o produto e adquire o bloqueio de escrita.
2. A validação de produto ativo e a retirada de estoque ocorrem depois do bloqueio, usando o saldo atual do banco.
3. A ordenação por identificador é aplicada antes do primeiro bloqueio, independentemente da ordem dos itens na venda.
4. A venda só muda para `FINALIZADA` após todos os itens serem processados.
5. Qualquer exceção desfaz a transação inteira, incluindo baixas já realizadas em memória.

### Entrada e saída manual

`ProdutoService.receberEstoque` e `ProdutoService.retirarEstoque` também adquirem o bloqueio antes de alterar o saldo:

```java
@Transactional
public Produto retirarEstoque(Long id, BigDecimal quantidade) {
    Produto produto = buscarEntidade(id);
    entityManager.refresh(
        produto,
        LockModeType.PESSIMISTIC_WRITE);
    produto.retirarEstoque(quantidade);
    return produto;
}
```

Consultas, listagens e alterações de preço ou descrição continuam sem bloqueio. O método `buscarPorId` apenas delega para `buscarEntidade`, sem `refresh` com lock.

### Ordenação determinística

Duas vendas que compartilham os mesmos produtos podem adquirir os bloqueios em ordens opostas se seguirem a ordem dos itens. A ordenação por `produto.id` garante que todas as transações solicitem os bloqueios na mesma ordem, reduzindo o risco de deadlock.

A ordenação não substitui o timeout do banco nem o tratamento de deadlock; ela apenas elimina a principal causa evitável no fluxo da venda.

## Teste de concorrência

O teste real está em:

```
src/test/java/com/curso/alsports/Aula11ConcorrenciaTests.java
```

A classe usa `@SpringBootTest` com o profile `test`, mas **não** usa `@Transactional`. Isso é essencial: se o teste abrisse uma transação, as chamadas aos serviços participariam da mesma transação e não haveria concorrência real.

Cada tarefa é submetida a um `ExecutorService` e aguarda um `CountDownLatch` para iniciar ao mesmo tempo. Os `Future` possuem timeout de 30 segundos. As chamadas são feitas aos beans injetados, portanto passam pelo proxy do Spring e abrem transações independentes.

O saldo e o status são conferidos por `JdbcTemplate`, em consultas fora das transações dos serviços.

### Cenários cobertos

| Teste | Verificação |
| --- | --- |
| `devePermitirApenasUmaFinalizacaoQuandoDuasVendasDisputamOMesmoSaldo` | Produto com `5.000`, duas vendas de `4.000`: exatamente 1 sucesso e 1 falha por saldo, saldo final `1.000`, 1 venda `FINALIZADA` e 1 `ABERTA`. |
| `deveCoordenarVendaERetiraManualConcorrentes` | Venda e retirada manual de `4.000` disputam o mesmo saldo: apenas uma operação conclui e o saldo não fica negativo. |
| `deveCoordenarVendaEEntradaManualConcorrentes` | Venda de `4.000` e entrada manual de `4.000`: as duas concluem e o saldo final é `5.000`. |
| `deveDesfazerBaixaDeTodosOsItensQuandoUmProdutoNaoPossuirSaldo` | Venda com dois itens, sendo o segundo sem saldo: nenhum produto é alterado e a venda permanece `ABERTA`. |
| `deveProcessarProdutosEmOrdemCrescenteSemDeadlock` | Duas vendas incluem os mesmos produtos em ordens opostas: ambas finalizam e o saldo de cada produto cai de `10.000` para `8.000`. |
| `deveRespeitarSaldoFracionadoEmFinalizacoesConcorrentes` | Produto com `2.000`, duas vendas de `1.500`: apenas uma finaliza e o saldo final é `0.500`. |

A mensagem esperada para falta de saldo é:

```
Quantidade para retirada maior que o estoque disponível
```

### Limpeza

Cada teste cria seus próprios participantes, produtos e categorias e remove os registros no bloco `finally`. A verificação de resíduos compara as contagens antes e depois de uma execução isolada da classe; as contagens permanecem idênticas.

## Testes unitários

Os testes de serviço usam Mockito e complementam os testes concorrentes:

- `src/test/java/com/curso/alsports/service/ProdutoServiceTest.java` verifica o lock em entrada e saída, a ausência de lock em consulta e a preservação do saldo quando a retirada excede o disponível.
- `src/test/java/com/curso/alsports/service/VendaServiceTest.java` verifica a ordem crescente dos locks, o lock antes da baixa, o saldo insuficiente, o produto inativo e a interrupção no segundo item sem saldo.

## Evidências da execução

Execução em PostgreSQL 16.13, banco `alsports_test`, profile `test`:

- suíte anterior à Aula 11: 158 testes, 0 falhas, 0 erros, 0 ignorados;
- suíte após a Aula 11: 173 testes, 0 falhas, 0 erros, 0 ignorados, em 16 classes;
- `Aula11ConcorrenciaTests`: 6 testes, 0 falhas;
- `ProdutoServiceTest`: 4 testes, 0 falhas;
- `VendaServiceTest`: 5 testes, 0 falhas;
- nenhuma migration criada ou alterada; `db.changelog-master.yaml` permaneceu inalterado.

## Como executar

Com o banco de teste configurado e as variáveis `DB_TEST_URL`, `DB_TEST_USERNAME` e `DB_TEST_PASSWORD` disponíveis:

```
.\mvnw.cmd test
```

Para executar apenas os testes concorrentes:

```
.\mvnw.cmd "-Dtest=Aula11ConcorrenciaTests" test
```

## Fora do escopo

Esta aula não implementa:

- reserva de estoque na abertura da venda;
- bloqueio distribuído;
- retry automático em caso de deadlock;
- controle de versão com `@Version`;
- `synchronized` ou locks em memória;
- alterações de schema;
- autenticação e autorização com Security/JWT;
- processamento assíncrono por filas.

## Checkpoints e pontos de quebra

Cada checkpoint tem uma saída observável. Se ela não aparecer, pare e corrija
antes de continuar.

| Checkpoint | Ação | Evidência de que passou |
| --- | --- | --- |
| 1 — observar o código vulnerável | Rodar o cenário sem lock | Duas vendas de `4.000` com saldo `5.000` confirmam `8.000` |
| 2 — injetar `EntityManager` | Adicionar a dependência no service | `entityManager` disponível no método transacionado |
| 3 — ordenar, recarregar e bloquear | `sorted(...)` + `refresh(..., PESSIMISTIC_WRITE)` antes da validação | Uma venda confirma, a outra falha; saldo final `1.000` |
| 4 — proteger entrada e saída manual | Mesmo lock em `receberEstoque`/`retirarEstoque` | Venda e retirada concorrentes não deixam saldo negativo |
| 5 — testar sem transação de classe | Remover `@Transactional` do teste e usar `ExecutorService` | Transações independentes de fato; `Future` com timeout de 30 s |
| 6 — verificar limpeza | Comparar contagens antes/depois da classe de teste | Nenhum resíduo de participantes, produtos ou categorias |

O ponto de quebra mais importante é o 3. Sem o `refresh` antes da validação, a
checagem de saldo usa o snapshot antigo; sem a ordenação, o cenário com produtos
em ordens opostas pode deadlockar.

## Diagnóstico orientado por evidências

| Sintoma | Causa provável | Como confirmar |
| --- | --- | --- |
| Duas vendas confirmadas acima do saldo | lock ausente ou adquirido depois da leitura | revisar `finalizar` linha a linha |
| Saldo negativo | `retirarEstoque` chamado fora da transação | verificar `@Transactional` no service |
| Venda parcialmente baixada | baixa fora da transação da venda | checar se o método é o `finalizar` transacionado |
| Deadlock entre duas vendas | itens não ordenados por `produto.id` | comparar ordem dos locks nos logs |
| Teste concorrente "passa" sempre | `@Transactional` na classe de teste | conferir anotações da classe de teste |
| Resíduos no banco após a suíte | limpeza fora do bloco `finally` | comparar contagens antes/depois |
| Erro de lock em banco não PostgreSQL | dialeto ou configuração diferente | confirmar PostgreSQL 16 e perfil `test` |

Consultas úteis (fora das transações dos serviços):

```sql
SELECT id, quantidade, ativo FROM produto WHERE id = ?;
SELECT id, status FROM venda WHERE id IN (?, ?);
SELECT pid, state, wait_event_type, wait_event, query
FROM pg_stat_activity WHERE datname = 'alsports_test';
```

## Questões de revisão

1. Por que atomicidade não resolve a condição de corrida?
2. O que muda entre `READ COMMITTED` e `REPEATABLE READ` no PostgreSQL?
3. Por que leitura e escrita não se bloqueiam com MVCC?
4. O que `PESSIMISTIC_WRITE` acrescenta ao `refresh`?
5. Por que ordenar por `produto.id` antes de adquirir os locks?
6. Por que o teste de concorrência não pode ter `@Transactional` de classe?
7. Por que não foi criada nenhuma migration nesta aula?

## Resumo

A concorrência é tratada no banco de dados, dentro da transação, com bloqueio pessimista de escrita em todas as operações que alteram saldo. A ordenação por identificador do produto torna a aquisição dos locks previsível. Os testes executam transações reais e simultâneas em PostgreSQL, comprovando que o sistema não confirma vendas acima do estoque disponível, não deixa saldo negativo e desfaz a venda inteira quando um item falha.

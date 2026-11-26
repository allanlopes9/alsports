# Aula 00 — GitHub e início do projeto AL Sports

## Apresentação da aula

Esta aula estabelece a base de trabalho do curso: um repositório no GitHub, um
histórico verificável e um projeto Spring Boot mínimo. O tema escolhido é a
**AL Sports**, uma API didática para controle de uma loja de artigos esportivos.

O histórico do AL Sports tem uma particularidade que este documento registra com
fidelidade: as tags `aula-00-inicio` e `aula-01-ambiente` apontam para o **mesmo
commit**. O marco inicial já contém uma aplicação Spring Boot capaz de iniciar e
responder `GET /api/health`. As aulas seguintes revisitam cada uma dessas camadas
com mais profundidade, em vez de fingir que o projeto começou vazio.

## Objetivos de aprendizagem

Ao concluir esta aula, você deve ser capaz de:

- explicar a diferença entre Git e GitHub;
- descrever commit, branch e tag como unidades de rastreabilidade;
- clonar um repositório e conferir o histórico recebido;
- identificar os arquivos que formam o marco inicial do AL Sports;
- criar um commit sem versionar segredos;
- localizar o estado inicial no histórico por tag.

## Fundamentos: controle de versão como memória verificável

Um repositório Git é mais do que uma pasta com arquivos: é um sistema que
registra **quem** mudou **o quê**, **quando** e **por quê**, permitindo voltar a
qualquer ponto confiável. Cada commit aponta para uma árvore completa de
arquivos; cada tag é um nome legível para um commit específico.

Três ideias sustentam o resto do curso:

1. **Rastreabilidade.** Um marco de aula não é uma descrição informal: é um
   commit identificável por hash e nomeado por tag.
2. **Reprodutibilidade.** Quem recebe o repositório recebe o mesmo código, as
   mesmas dependências declaradas e o mesmo histórico.
3. **Pontos de quebra.** Se um experimento posterior falhar, existe um estado
   anterior conhecido para comparação — sem apagar o que foi feito.

Git é a ferramenta local que calcula e armazena esses objetos. GitHub é um
serviço remoto que hospeda cópias do repositório e oferece colaboração. São
coisas diferentes: é possível usar Git sem GitHub, mas não GitHub sem Git.

### Unidade lógica e rastreabilidade

Um commit deve representar uma unidade lógica de trabalho. No AL Sports, cada
conclusão de aula foi fechada com uma mensagem descritiva e uma tag. As tags
deste curso são **imutáveis por convenção**: elas servem como referência de
estudo e não devem ser movidas para esconder uma correção.

## Pré-requisitos

- Git instalado e disponível no terminal (`git --version`).
- JDK 21 instalado (detalhes na Aula 01).
- Conta no GitHub.
- Um diretório de trabalho escolhido para os projetos do curso.

> Este documento não pressupõe acesso a um repositório remoto específico. Os
> comandos abaixo são genéricos; os dados de autoria e endereço remoto são
> fornecidos por quem executa o curso.

## 1. Git e GitHub não são a mesma coisa

| Ferramenta | O que faz | Onde vive |
| --- | --- | --- |
| Git | calcula hashes, guarda objetos, cria commits e tags | no seu computador |
| GitHub | hospeda o repositório, recebe pushes, mostra o histórico na web | na nuvem |

O modelo mental correto é: você trabalha em uma cópia local completa e
sincroniza essa cópia com uma remota. O `push` publica; o `clone` recebe; o
`commit` acontece localmente.

## 2. Organização adotada no curso

O projeto do estudante é independente do material de referência. Cada pessoa
trabalha em seu próprio repositório, com seu nome de aplicação, seu pacote Java
e seu tema. No AL Sports, o pacote raiz é `com.curso.alsports` e o artefato
Maven é `alsports`.

Essa separação explica por que os documentos das aulas descrevem conceitos e
contratos, mas os exemplos de código vêm sempre do marco correspondente do AL
Sports.

## 3. Criando e clonando o repositório

O fluxo básico é:

```bash
# clonar um repositório existente
git clone <url-do-seu-repositorio>

# entrar na pasta
cd alsports

# conferir o estado
git status
git log --oneline --decorate
```

Se o repositório foi criado vazio, o primeiro ciclo é:

```bash
git init
git add README.md .gitignore .gitattributes
git commit -m "docs: estrutura inicial do AL Sports"
git remote add origin <url-do-seu-repositorio>
git push -u origin main
```

O endereço remoto e a identidade de autor são dados pessoais: nunca devem ser
copiados de outro projeto.

## 4. HTTPS e SSH

- **HTTPS** usa seu usuário e token do GitHub; funciona em qualquer rede, mas
  pode pedir credenciais com mais frequência.
- **SSH** usa um par de chaves; a chave privada fica apenas na sua máquina e
  nunca vai para o repositório.

Escolha um dos dois e mantenha a escolha consistente. Se um clone falha com
`Permission denied (publickey)`, o problema é de chave SSH; se falha com
`Repository not found`, o problema é de endereço ou permissão de acesso.

## 5. Identidade usada nos commits

```bash
git config --global user.name "Seu Nome"
git config --global user.email "seu-email@example.com"
```

Sem essa configuração, o Git recusa o commit com `Author identity unknown`.

## 6. Arquivos do marco inicial

O marco `aula-00-inicio` contém **10 arquivos rastreados**, dos quais **3 são
arquivos Java** (2 classes de aplicação e 1 classe de teste):

```text
.gitattributes
.gitignore
.mvn/wrapper/maven-wrapper.properties
mvnw
mvnw.cmd
pom.xml
src/main/java/com/curso/alsports/AlsportsApplication.java
src/main/java/com/curso/alsports/controller/HealthController.java
src/main/resources/application.properties
src/test/java/com/curso/alsports/AlsportsApplicationTests.java
```

A classe principal e o health check já existem nesse marco:

```java
@SpringBootApplication
public class AlsportsApplication {

    public static void main(String[] args) {
        SpringApplication.run(AlsportsApplication.class, args);
    }
}
```

```java
@RestController
@RequestMapping("/api")
public class HealthController {

    @GetMapping("/health")
    public String health() {
        return "AL Sports API funcionando!";
    }
}
```

O `application.properties` do marco contém apenas:

```properties
spring.application.name=alsports
```

E o teste inicial verifica o carregamento do contexto:

```java
@SpringBootTest
class AlsportsApplicationTests {

    @Test
    void contextLoads() {
    }
}
```

## 7. Primeiro ciclo de versionamento

A sequência segura é:

1. `git status` — veja o que existe e o que está não rastreado;
2. `git add <arquivos>` — escolha explicitamente os arquivos;
3. `git diff --cached` — revise o que será registrado;
4. `git commit -m "..."` — crie a unidade lógica;
5. `git push` — publique apenas quando quiser compartilhar.

Evite `git add .` nos primeiros ciclos: ele pode incluir arquivos locais que
você não revisou, como `.env`, credenciais ou artefatos de build.

## 8. Segurança desde o primeiro commit

Nunca versionar:

- senhas e tokens;
- chaves privadas;
- chave JWT;
- arquivo `.env`;
- dados pessoais reais usados apenas em desenvolvimento.

O `.gitignore` do marco inicial já exclui `target/`, diretórios de IDE e o JAR
do wrapper. O `.env` passa a ser ignorado explicitamente na Aula 05, quando as
variáveis de ambiente entram na configuração.

> Um `.gitignore` não apaga um segredo que já entrou em um commit. Se isso
> acontecer, o segredo deve ser rotacionado — não apenas removido do arquivo.

## 9. Commit, branch e tag

| Conceito | Função no curso |
| --- | --- |
| Commit | registra uma unidade de trabalho com mensagem e hash |
| Branch | isola uma linha de desenvolvimento (por exemplo, `aula-17`) |
| Tag | nomeia um commit como marco de entrega (por exemplo, `aula-00-inicio`) |

Tags anotadas guardam autor, data e mensagem. Prefira:

```bash
git tag -a aula-00-inicio -m "Conclusão da Aula 00"
```

Não use `--force` para publicar e não mova tags já compartilhadas.

## 10. Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-00-inicio` |
| Commit | `ccba2f249acf7f4c3c858b864dc71e379a7981d2` |
| Mensagem | `Conclusão da Aula 00` |
| Arquivos rastreados | 10 |
| Classes Java | 3 |
| Testes (`@Test`) | 1 (`contextLoads`) |
| Tag `aula-01-ambiente` | aponta ao mesmo commit |

Para conferir localmente:

```bash
git show aula-00-inicio:src/main/java/com/curso/alsports/controller/HealthController.java
git rev-list -n 1 aula-00-inicio
git diff --stat aula-00-inicio aula-01-ambiente
```

## 11. Problemas frequentes

| Sintoma | Causa provável | Diagnóstico |
| --- | --- | --- |
| `git não é reconhecido` | Git fora do PATH | `git --version` em um terminal novo |
| `Repository not found` | endereço ou permissão errada | conferir URL e conta |
| `Permission denied (publickey)` | chave SSH ausente | testar `ssh -T git@github.com` |
| `Author identity unknown` | identidade não configurada | `git config --global user.name/email` |
| `src refspec main does not match any` | branch ainda não nomeada `main` | `git branch -m main` |
| Push rejeitado | histórico remoto divergente | `git pull --rebase` após entender a divergência |
| Arquivo ignorado não aparece | regra no `.gitignore` | `git check-ignore -v <arquivo>` |
| `src` não encontrado | pasta de trabalho errada | `pwd` e `git rev-parse --show-toplevel` |

## 12. Perguntas de revisão

1. Por que um commit é uma unidade de rastreabilidade e uma tag é um marco?
2. O que muda quando você faz `push`? E quando faz apenas `commit`?
3. Por que `git add .` pode ser perigoso no primeiro commit?
4. Como você prova, usando o Git, que as Aulas 00 e 01 têm o mesmo código?
5. O que fazer se uma senha foi parar em um commit antigo?

## Checklist do estudante

- [ ] Repositório clonado ou criado com sucesso.
- [ ] Identidade de autor configurada.
- [ ] `.gitignore` e `.gitattributes` presentes.
- [ ] Commit inicial com mensagem descritiva.
- [ ] Tag do marco criada e conferida com `git tag -l`.
- [ ] Nenhum segredo versionado.

## Ponto de quebra da Aula 00

Você concluiu esta aula quando consegue responder, apenas com comandos Git,
quais arquivos existiam no início do curso, em qual commit eles foram
registrados e como o marco `aula-00-inicio` se relaciona com
`aula-01-ambiente`.

### Comandos de verificação

```bash
git rev-list -n 1 aula-00-inicio
git ls-tree -r --name-only aula-00-inicio
git diff --stat aula-00-inicio aula-01-ambiente
```

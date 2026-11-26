# Aula 01 — Configuração de ambiente

## Apresentação da aula

Esta aula fixa as ferramentas usadas durante todo o curso. O marco
`aula-01-ambiente` aponta para o **mesmo commit** do marco anterior
(`ccba2f2`), o que é uma forma honesta de registrar que, no histórico do AL
Sports, ambiente e projeto inicial foram fechados juntos. Aqui o foco muda: em
vez de perguntar "o que foi versionado?", perguntamos "o que precisa estar
instalado e configurado para este código executar?".

## Resultados de aprendizagem

Ao final, você deve ser capaz de:

- distinguir código-fonte, bytecode, JVM, JDK e JRE;
- explicar por que a IDE não é o compilador nem o framework;
- verificar versões de Java, Maven e PostgreSQL no terminal;
- usar o Maven Wrapper para reproduzir o build;
- diagnosticar erros típicos de versão, porta e dependência;
- reconhecer a compatibilidade `jakarta.*` usada pelo Spring Boot 4.

## Pré-requisitos

- Sistema operacional com terminal (Windows PowerShell, macOS ou Linux).
- Permissão para instalar software.
- Acesso à internet para o Maven baixar dependências na primeira execução.

## Fundamentos teóricos do ambiente Java

### Código-fonte, bytecode e máquina virtual

Você escreve `.java`. O compilador `javac` transforma esse texto em `.class`,
que contém **bytecode**. A JVM interpreta e otimiza esse bytecode. Por isso um
`.class` gerado com uma versão mais nova de Java não roda em uma JVM mais antiga.

### JDK, JRE e JVM

| Item | Contém | Papel |
| --- | --- | --- |
| JVM | máquina virtual | executa bytecode |
| JRE | JVM + bibliotecas | ambiente de execução |
| JDK | JRE + `javac` + ferramentas | ambiente de desenvolvimento |

Para desenvolver e compilar, instale o **JDK**. O curso usa **Java 21**.

### Ambiente do sistema, IDE e projeto

Três camadas costumam ser confundidas:

1. **Sistema:** o Java e o Maven instalados e visíveis no `PATH`.
2. **IDE:** o editor que chama essas ferramentas (IntelliJ IDEA, por exemplo).
3. **Projeto:** o `pom.xml` e o wrapper, que declaram versão e dependências.

Uma IDE pode usar um JDK diferente do terminal. Quando "funciona na IDE" e
"falha no terminal", a causa é quase sempre essa divergência.

### IDE não é linguagem, compilador nem framework

O IntelliJ IDEA fornece autocompletar, navegação e atalhos para Maven. Ele não
substitui o `javac`, não define a versão de Java e não é o Spring Boot. O
projeto continua compilando fora da IDE.

### Build, dependências e reprodutibilidade

O Maven lê o `pom.xml`, resolve dependências e executa fases como `compile`,
`test`, `package` e `verify`. O Maven Wrapper (`mvnw` / `mvnw.cmd`) registra a
versão do Maven no arquivo `.mvn/wrapper/maven-wrapper.properties`, para que
outra máquina use a mesma versão sem instalar manualmente.

### Servidor web e contêiner

O Spring Boot 4 usa um **servidor embutido**. Você não instala um Tomcat à
parte: a aplicação `main` sobe a porta HTTP diretamente. Isso simplifica o
ambiente e torna o `GET /api/health` o primeiro sinal de que tudo está certo.

### Compatibilidade `javax.*` e `jakarta.*`

Versões antigas de Java EE usavam `javax.*`; versões modernas do Spring usam
`jakarta.*`. Misturar as duas em um mesmo projeto gera falhas de compilação ou
de inicialização. O `pom.xml` do AL Sports declara starters do Spring Boot
4.0.7, que usam `jakarta.*`.

## 1. Instalação e verificação

### Windows (PowerShell)

```powershell
java -version
javac -version
mvn -version
.\mvnw.cmd -version
```

### macOS ou Linux

```bash
java -version
javac -version
mvn -version
./mvnw -version
```

Esperado: Java 21 no `java`, `javac` e no output do Maven; Maven 3.9.x quando
instalado localmente.

### PostgreSQL

O curso usa PostgreSQL 16. A verificação depende de como ele foi instalado:

```powershell
Get-Service | Where-Object { $_.Name -like '*postgres*' }
```

Não é necessário criar usuários ou bancos nesta aula; isso aparece na Aula 04.
As variáveis de conexão são tratadas como configuração local, nunca como texto
no repositório.

### IntelliJ IDEA

Instale a edição que suporte Spring Boot e confirme:

- `File > Project Structure > SDK` apontando para JDK 21;
- Maven importado a partir do `pom.xml`, não substituído por uma biblioteca
  manual;
- execução pela classe `AlsportsApplication` ou pelo plugin Spring Boot.

## 2. Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-01-ambiente` |
| Commit | `ccba2f249acf7f4c3c858b864dc71e379a7981d2` |
| Diferença em relação à Aula 00 | nenhuma (`git diff` vazio) |
| Arquivos rastreados | 10 |
| Java declarado no `pom.xml` | 21 |
| Spring Boot declarado no `pom.xml` | 4.0.7 |
| Wrapper | `mvnw`, `mvnw.cmd`, `.mvn/wrapper/maven-wrapper.properties` |

O `pom.xml` do marco declara, entre outras dependências:

```xml
<parent>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-parent</artifactId>
    <version>4.0.7</version>
</parent>

<properties>
    <java.version>21</java.version>
</properties>
```

E os starters iniciais:

```xml
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-validation</artifactId>
</dependency>
<dependency>
    <groupId>org.springframework.boot</groupId>
    <artifactId>spring-boot-starter-webmvc</artifactId>
</dependency>
```

## 3. Primeira execução

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Com a aplicação no ar:

```powershell
curl.exe http://localhost:8080/api/health
```

No marco desta aula, a resposta é `AL Sports API funcionando!`. Na Aula 02 o
contrato é simplificado para `OK`.

## 4. Diagnóstico orientado por evidências

| Sintoma | Causa provável | Como confirmar |
| --- | --- | --- |
| `java` funciona, `javac` não | JRE sem JDK | `javac -version` falha |
| IDE e terminal mostram versões diferentes | JDKs distintos configurados | comparar `java -version` com o SDK da IDE |
| `UnsupportedClassVersionError` | bytecode mais novo que a JVM | comparar versões |
| Porta 8080 ocupada | outro processo escutando | `netstat -ano | findstr :8080` |
| Dependência não baixada | rede, proxy ou repositório | primeira linha do erro do Maven |
| `mvn` não reconhecido | PATH ou wrapper ausente | usar `.\mvnw.cmd` |

## 5. Atividade prática orientada

**Parte A — mapa conceitual.** Desenhe a relação entre `.java`, `.class`, JVM,
JDK, Maven e IDE.

**Parte B — inventário reproduzível.** Registre as versões obtidas com os
comandos da seção 1 e compare com as declaradas no `pom.xml`.

**Parte C — experimento de compilação.** Rode `clean test` pelo terminal e pela
IDE. Compare os resultados.

**Parte D — ciclo de execução.** Suba a aplicação, consulte `/api/health` e derrube
o processo. Repita usando apenas o terminal.

## 6. Questões de revisão

1. Por que `javac` faz parte do JDK, mas não do JRE?
2. O que acontece quando o bytecode foi gerado com uma versão superior à JVM?
3. Por que duas pessoas com a mesma IDE podem ter resultados diferentes?
4. O que o wrapper resolve que o `mvn` instalado não resolve?
5. Por que o health check é um bom primeiro teste de ambiente?

## Checklist do estudante

- [ ] JDK 21 visível no terminal.
- [ ] Maven ou wrapper funcionando.
- [ ] PostgreSQL instalado e serviço ativo.
- [ ] IDE apontando para o mesmo JDK do terminal.
- [ ] `mvnw clean test` concluído com sucesso.
- [ ] `GET /api/health` respondendo.

## Ponto de quebra da Aula 01

Você concluiu esta aula quando consegue executar o marco `aula-01-ambiente` fora
da IDE e explicar, com evidências de versão, por que ele executa.

### Comandos de verificação

```bash
git rev-list -n 1 aula-01-ambiente
git diff --stat aula-00-inicio aula-01-ambiente
java -version
mvn -version
```

# Aula 02 — Criação do projeto Spring Boot

## Apresentação da aula

Esta aula transforma o esqueleto inicial em um projeto Spring Boot nomeado,
documentado e com um contrato HTTP mínimo. No marco `aula-02-projeto-spring-boot`,
o tema **AL Sports** é escrito em `docs/tema-do-projeto.md`, o health controller
muda de pacote e passa a responder `OK`, e o `spring.application.name` é
declarado.

## Resultado esperado

```text
GET http://localhost:8080/api/health  →  OK
```

## Objetivos de aprendizagem

- explicar o que é uma API e o que a distingue de uma aplicação com páginas;
- identificar recurso, URI, endpoint, método HTTP e código de status;
- descrever o caminho de uma requisição até o controller;
- explicar inversão de controle e o papel do Spring Boot;
- criar e executar o projeto com o Maven Wrapper;
- documentar o tema e ligar o projeto ao repositório.

## Fundamentos teóricos — aplicações e APIs

### O que é uma aplicação e o que é uma API

Uma aplicação é um programa que executa uma função para um usuário ou outro
sistema. Uma API (*Application Programming Interface*) é um contrato pelo qual
um sistema expõe capacidades para outro programa. Nem toda API é uma API Web:
uma biblioteca também tem API.

### API Web e aplicação Web com páginas

Uma aplicação Web tradicional devolve HTML para um navegador. Uma API Web
devolve dados, normalmente JSON, para clientes como outro serviço, um app
mobile ou um script. O AL Sports é uma API: ele não renderiza páginas.

### Cliente-servidor e HTTP

O cliente envia uma requisição; o servidor processa e devolve uma resposta.
HTTP é o protocolo dessa conversa. Uma requisição tem método, URI, cabeçalhos e
corpo opcional; uma resposta tem status, cabeçalhos e corpo opcional.

### Recurso, URI e endpoint

- **Recurso:** algo identificado pelo servidor (um produto, uma categoria).
- **URI:** o endereço que identifica o recurso (`/api/produtos/10`).
- **Endpoint:** a combinação de URI e método que executa uma operação.

### Métodos HTTP usados no curso

| Método | Uso típico | Idempotente? |
| --- | --- | --- |
| `GET` | consultar | sim |
| `POST` | criar ou executar ação | não |
| `PUT` | substituir recurso | sim |
| `PATCH` | alterar parte do recurso | não garantido |
| `DELETE` | remover | sim |

Idempotência significa que repetir a mesma requisição produz o mesmo estado
final. Isso não significa que a resposta seja sempre idêntica.

### Códigos de status

| Código | Significado no curso |
| --- | --- |
| 200 OK | sucesso em consulta ou alteração |
| 201 Created | recurso criado |
| 400 Bad Request | dados inválidos |
| 401 Unauthorized | autenticação ausente ou inválida |
| 403 Forbidden | perfil insuficiente |
| 404 Not Found | recurso inexistente |
| 409 Conflict | conflito de estado ou duplicidade |

### JSON e representação

JSON é o formato de representação usado pela API. Um objeto do domínio e sua
representação JSON **não são a mesma coisa**: o domínio contém regras; o JSON é
apenas um retrato departe do estado, escolhido para o cliente.

### REST e contrato

REST é um estilo de arquitetura: recursos identificados por URI, interface
uniforme, mensagens auto-descritivas e comunicação stateless. O cliente não
depende de sessão mantida no servidor. O contrato é a promessa pública da API;
mudá-lo sem versão pode quebrar clientes.

### Camadas e fluxo da requisição

No Spring Boot, uma requisição passa pelo servidor embutido, pela cadeia de
filtros/security, pelo `DispatcherServlet`, pelo controller e, quando aplicável,
por service e repository. Cada camada tem uma responsabilidade diferente.

### Inversão de controle e container Spring

Você não cria manualmente todas as instâncias. O container Spring cria e injeta
dependências. A anotação `@SpringBootApplication` ativa varredura de componentes,
configuração automática e a classe `main`.

### O que o health verifica

Nesta aula, `/api/health` verifica apenas que o processo web está no ar e que o
controller responde. Ele **não** consulta banco de dados — isso seria uma
decisão de prontidão de produção, fora do escopo didático desta aula.

## 1. Tema do projeto

O arquivo `docs/tema-do-projeto.md` do marco registra:

```markdown
# AL Sports

## Tema

Loja de artigos esportivos.

## Descrição

A AL Sports é uma API para controle de uma loja de artigos esportivos,
permitindo o gerenciamento dos produtos disponíveis para venda.

## Domínio inicial

Produtos esportivos.

## Exemplos de produtos

- Camisetas esportivas
- Shorts
- Tênis
- Bolas
- Meias
- Acessórios esportivos
```

O tema precisa ser pequeno o suficiente para evoluir ao longo das aulas 00–17 e
grande o bastante para exigir classificação, estoque, vendas e autenticação.

## 2. Nomes técnicos escolhidos

| Item | Valor |
| --- | --- |
| Repositório / artefato | `alsports` |
| `groupId` | `com.curso` |
| Pacote raiz | `com.curso.alsports` |
| Classe principal | `AlsportsApplication` |
| Nome da aplicação | `spring.application.name=alsports` |

Esses nomes aparecem no `pom.xml`, nos pacotes Java e na configuração. Mantê-los
consistentes evita erros de varredura de componentes.

## 3. Estrutura gerada no marco

```text
docs/tema-do-projeto.md
pom.xml
mvnw
mvnw.cmd
.mvn/wrapper/maven-wrapper.properties
src/main/java/com/curso/alsports/AlsportsApplication.java
src/main/java/com/curso/alsports/api/HealthController.java
src/main/resources/application.properties
src/test/java/com/curso/alsports/AlsportsApplicationTests.java
```

O health controller foi movido do pacote `controller` para `api` nesta aula:

```java
package com.curso.alsports.api;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class HealthController {

    @GetMapping("/api/health")
    public String health() {
        return "OK";
    }
}
```

## 4. Entendendo o `pom.xml`

```xml
<groupId>com.curso</groupId>
<artifactId>alsports</artifactId>
<version>0.0.1-SNAPSHOT</version>
<name>AL Sports</name>
<description>API didática para controle da loja de artigos esportivos</description>
```

As coordenadas identificam o artefato no repositório Maven. Os starters
agrupam dependências: `spring-boot-starter-webmvc` traz o servidor e o suporte
a controllers; `spring-boot-starter-validation` traz Bean Validation. No
escopo de teste, `spring-boot-starter-webmvc-test` fornece infraestrutura para
testes HTTP.

O plugin `spring-boot-maven-plugin` empacota a aplicação e habilita o goal
`spring-boot:run`.

## 5. Maven Wrapper

No Windows:

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
```

Em macOS ou Linux:

```bash
./mvnw clean test
./mvnw spring-boot:run
```

O wrapper usa a versão registrada em `.mvn/wrapper/maven-wrapper.properties`,
tornando o build reproduzível mesmo sem Maven instalado no sistema.

## 6. Executando e testando o health

```powershell
.\mvnw.cmd clean test
.\mvnw.cmd spring-boot:run
curl.exe http://localhost:8080/api/health
```

Esperado: `OK`.

Se o endpoint retornar 404, confira o pacote da classe, a anotação
`@RestController` e se a aplicação foi iniciada a partir do pacote raiz
`com.curso.alsports`.

## 7. Evidências do marco

| Evidência | Valor |
| --- | --- |
| Tag | `aula-02-projeto-spring-boot` |
| Commit | `4b1636ab8167970de67a2341f966fb9f4ed1d937` |
| Arquivos rastreados | 11 |
| Classes Java | 3 |
| Testes (`@Test`) | 1 (`contextLoads`) |
| Endpoint criado | `GET /api/health` |
| Resposta | `OK` |
| Diferença da Aula 01 | tema documentado, health movido para `api`, nome da aplicação |

## 8. Problemas frequentes

| Sintoma | Diagnóstico |
| --- | --- |
| Java 21 não aparece na IDE | configurar o SDK do projeto |
| Maven não termina de sincronizar | verificar rede e `pom.xml` |
| `pom.xml` não está na raiz | abrir a pasta correta do projeto |
| Porta 8080 ocupada | encerrar o processo ou trocar a porta |
| Endpoint retorna 404 | conferir pacote raiz e mapeamento |
| `package` não corresponde à pasta | mover o arquivo para o diretório do pacote |
| `remote origin` já existe | usar `git remote set-url` com cuidado |
| Push foi para o projeto errado | conferir `git remote -v` antes de publicar |

## 9. Atividade orientada

**Parte A — definição do domínio.** Escreva o tema, a entidade de classificação
e a entidade principal do seu projeto.

**Parte B — criação.** Gere o projeto com os mesmos parâmetros e dependências.

**Parte C — primeira funcionalidade.** Implemente o health endpoint e teste no
navegador e no terminal.

**Parte D — documentação e Git.** Registre o tema no repositório e feche a
atividade com um commit e uma tag.

## 10. Perguntas de revisão

1. Por que uma API não é a mesma coisa que um site com páginas?
2. O que torna `GET` idempotente?
3. O que o servidor embutido eliminou da configuração do ambiente?
4. Por que o pacote raiz importa para o Spring Boot?
5. O que exatamente o health endpoint prova nesta aula?

## Checklist do estudante

- [ ] `docs/tema-do-projeto.md` criado.
- [ ] `pom.xml` com Java 21 e Spring Boot 4.0.7.
- [ ] `AlsportsApplication` no pacote raiz.
- [ ] `GET /api/health` retornando `OK`.
- [ ] `clean test` concluído.
- [ ] Commit e tag do marco registrados.

## Ponto de quebra da Aula 02

Você concluiu esta aula quando outra pessoa consegue clonar seu marco, rodar
`clean test`, subir a aplicação e obter `OK` em `/api/health` sem receber
instruções adicionais.

### Comandos de verificação

```bash
git show aula-02-projeto-spring-boot:docs/tema-do-projeto.md
git show aula-02-projeto-spring-boot:src/main/java/com/curso/alsports/api/HealthController.java
./mvnw clean test
```

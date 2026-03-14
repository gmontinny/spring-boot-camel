# Integrando APIs REST com Spring Boot e Apache Camel: Um Guia Prático Completo

## Introdução

Imagine que você precisa consumir dados de uma API externa, transformá-los e persistir em um banco de dados — tudo de forma automatizada, desacoplada e resiliente. Esse é um cenário extremamente comum em arquiteturas de microsserviços e pipelines de dados. Neste artigo, vamos construir exatamente isso utilizando **Spring Boot 3.5** e **Apache Camel 4.8**, consumindo a [FakeStoreAPI](https://fakestoreapi.com/) e persistindo produtos, carrinhos e usuários em um **PostgreSQL**.

Ao final, você terá uma compreensão sólida de:
- O que é o Apache Camel e por que utilizá-lo
- Como funciona o padrão Enterprise Integration Patterns (EIP)
- A arquitetura completa do projeto, camada por camada
- Como cada rota Camel funciona internamente
- Como o Flyway, JPA e Docker se integram ao ecossistema

---

## O que é o Apache Camel?

O **Apache Camel** é um framework de integração open-source que implementa os **Enterprise Integration Patterns (EIP)** — um conjunto de padrões consagrados para resolver problemas de integração entre sistemas. Pense nele como um "canivete suíço" para conectar sistemas heterogêneos.

### O Problema que o Camel Resolve

Sem o Camel, integrar uma API REST com um banco de dados exigiria:
1. Escrever código HTTP manualmente (RestTemplate, WebClient, HttpClient)
2. Deserializar o JSON manualmente
3. Iterar sobre os objetos e salvar um a um
4. Gerenciar erros, retentativas e logging em cada etapa

Com o Camel, tudo isso se resume a uma **rota declarativa**:

```
API REST → Deserialização JSON → Split (dividir lista) → Persistência JPA
```

### Conceitos Fundamentais do Camel

| Conceito | Descrição |
|---|---|
| **Route** | Um pipeline que define o fluxo de dados do ponto A ao ponto B |
| **Endpoint** | Uma origem ou destino de dados (HTTP, JPA, File, JMS, etc.) |
| **Exchange** | O "envelope" que carrega a mensagem através da rota |
| **Processor** | Um componente que transforma ou manipula a mensagem |
| **Component** | Um conector para uma tecnologia específica (HTTP, JPA, Kafka, etc.) |
| **DSL (Domain Specific Language)** | A linguagem fluente usada para definir rotas (Java DSL, XML DSL, YAML DSL) |

O Camel possui mais de **300 componentes** prontos para uso — desde conectores para bancos de dados, filas de mensagens, protocolos de rede, serviços cloud (incluindo AWS), até sistemas de arquivos.

### O Padrão EIP na Prática

Os Enterprise Integration Patterns que utilizamos neste projeto são:

```
┌─────────────┐     ┌──────────────┐     ┌─────────┐     ┌─────────────┐
│   Timer      │────▶│  HTTP GET    │────▶│Unmarshal│────▶│   Splitter  │
│  (Consumer)  │     │  (Producer)  │     │ (JSON)  │     │  (EIP)      │
└─────────────┘     └──────────────┘     └─────────┘     └──────┬──────┘
                                                                │
                                                    ┌───────────▼───────────┐
                                                    │   Para cada item:     │
                                                    │   JPA Persist + Log   │
                                                    └───────────────────────┘
```

- **Timer**: Padrão *Polling Consumer* — dispara a rota em intervalos definidos
- **Content Enricher**: A chamada HTTP enriquece a mensagem com dados externos
- **Message Translator**: O unmarshal converte JSON em objetos Java
- **Splitter**: Divide uma lista em mensagens individuais para processamento unitário

---

## Arquitetura do Projeto

### Visão Geral

```
┌──────────────────────────────────────────────────────────────────┐
│                        Spring Boot Application                    │
│                                                                    │
│  ┌──────────────┐    ┌──────────────────────────────────────┐    │
│  │  Dotenv       │    │         Apache Camel Context          │    │
│  │  (.env file)  │    │                                      │    │
│  │  ┌─────────┐  │    │  ┌────────────────────────────────┐  │    │
│  │  │DB_URL   │  │    │  │       FakeStoreRoute           │  │    │
│  │  │DB_USER  │──┼───▶│  │                                │  │    │
│  │  │DB_PASS  │  │    │  │  Route 1: fetchProducts        │  │    │
│  │  └─────────┘  │    │  │  Route 2: fetchCarts           │  │    │
│  └──────────────┘    │  │  Route 3: fetchUsers            │  │    │
│                       │  └──────────┬─────────────────────┘  │    │
│                       └─────────────┼────────────────────────┘    │
│                                     │                              │
│  ┌──────────────────────────────────▼──────────────────────────┐  │
│  │                    Camada de Modelo (JPA)                    │  │
│  │  ┌──────────┐    ┌──────────┐    ┌──────────┐              │  │
│  │  │ Product  │    │   Cart   │    │   User   │              │  │
│  │  │  @Entity │    │  @Entity │    │  @Entity │              │  │
│  │  └──────────┘    └──────────┘    └──────────┘              │  │
│  └─────────────────────────┬───────────────────────────────────┘  │
│                             │                                      │
│  ┌──────────────────────────▼──────────────────────────────────┐  │
│  │                  Flyway Migrations                           │  │
│  │              V1__Create_tables.sql                           │  │
│  └──────────────────────────┬──────────────────────────────────┘  │
└──────────────────────────────┼──────────────────────────────────────┘
                               │
                    ┌──────────▼──────────┐
                    │    PostgreSQL 15     │
                    │  ┌───────────────┐  │
                    │  │ product       │  │
                    │  │ cart          │  │
                    │  │ cart_products │  │
                    │  │ users         │  │
                    │  └───────────────┘  │
                    └─────────────────────┘
```

### Estrutura de Pacotes

```
br.com.springcamel/
├── SpringCamelApplication.java   # Ponto de entrada + carregamento do .env
├── model/
│   ├── Product.java              # Entidade JPA para produtos
│   ├── Cart.java                 # Entidade JPA para carrinhos (com @ElementCollection)
│   └── User.java                 # Entidade JPA para usuários (com @Embedded)
├── repository/
│   ├── ProductRepository.java    # Spring Data JPA Repository
│   ├── CartRepository.java
│   └── UserRepository.java
└── route/
    └── FakeStoreRoute.java       # Definição das 3 rotas Camel
```

Cada pacote tem uma responsabilidade clara:
- **model**: Entidades JPA que representam tanto o schema do banco quanto a estrutura do JSON da API
- **repository**: Interfaces Spring Data JPA (não são usadas diretamente pelo Camel, mas ficam disponíveis para futuras consultas)
- **route**: Definição das rotas Camel — o coração da integração

---

## Mergulhando no Código

### 1. O Ponto de Entrada: SpringCamelApplication

```java
@SpringBootApplication
public class SpringCamelApplication {

    public static void main(String[] args) {
        Dotenv dotenv = Dotenv.configure().ignoreIfMissing().load();
        dotenv.entries().forEach(entry ->
            System.setProperty(entry.getKey(), entry.getValue())
        );
        SpringApplication.run(SpringCamelApplication.class, args);
    }
}
```

Antes mesmo do Spring inicializar, a biblioteca **dotenv-java** carrega as variáveis do arquivo `.env` e as injeta como System Properties. Isso permite que o `application.yml` resolva placeholders como `${DB_URL}` de forma transparente:

```yaml
spring:
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:5432/spring_camel}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    hibernate:
      ddl-auto: update
```

O valor após os `:` (ex: `jdbc:postgresql://localhost:5432/spring_camel`) é o **fallback** — usado caso a variável não esteja definida.

### 2. As Entidades JPA: Mapeando JSON para Tabelas

A FakeStoreAPI retorna JSONs com estruturas aninhadas. O desafio é mapear esses JSONs diretamente para entidades JPA sem precisar de DTOs intermediários. Vamos analisar cada modelo:

#### Product — O Caso Simples

```java
@Data
@Entity
@Table(name = "product")
@JsonIgnoreProperties(ignoreUnknown = true)
public class Product {
    @Id
    private Long id;
    private String title;
    private Double price;
    @Column(columnDefinition = "TEXT")
    private String description;
    private String category;
    private String image;
}
```

O JSON da API:
```json
{
  "id": 1,
  "title": "Fjallraven - Foldsack No. 1 Backpack",
  "price": 109.95,
  "description": "Your perfect pack for everyday use...",
  "category": "men's clothing",
  "image": "https://fakestoreapi.com/img/81fPKd-2AYL._AC_SL1500_.jpg",
  "rating": { "rate": 3.9, "count": 120 }
}
```

Pontos-chave:
- `@JsonIgnoreProperties(ignoreUnknown = true)` — Ignora o campo `rating` que existe no JSON mas não no modelo. Sem essa anotação, o Jackson lançaria uma exceção ao encontrar propriedades desconhecidas.
- `@Column(columnDefinition = "TEXT")` — Garante que descrições longas não sejam truncadas pelo `VARCHAR(255)` padrão.
- `@Data` (Lombok) — Gera automaticamente getters, setters, toString, equals e hashCode.

#### Cart — O Caso com Coleção Embutida

```java
@Data
@Entity
@Table(name = "cart")
@JsonIgnoreProperties(ignoreUnknown = true)
public class Cart {
    @Id
    private Long id;
    private Long userId;
    private String date;

    @ElementCollection
    @CollectionTable(name = "cart_products", joinColumns = @JoinColumn(name = "cart_id"))
    private List<CartProduct> products;

    @Data
    @Embeddable
    public static class CartProduct {
        private Long productId;
        private Integer quantity;
    }
}
```

O JSON da API:
```json
{
  "id": 1,
  "userId": 1,
  "date": "2020-03-02T00:00:00.000Z",
  "products": [
    { "productId": 1, "quantity": 4 },
    { "productId": 2, "quantity": 1 }
  ]
}
```

Aqui temos um padrão interessante: `@ElementCollection` com `@Embeddable`. Diferente de um relacionamento `@OneToMany` que exigiria uma entidade separada com seu próprio ciclo de vida, o `@ElementCollection` trata a lista de produtos do carrinho como **value objects** — eles existem apenas no contexto do carrinho pai.

Isso gera a tabela `cart_products`:

```sql
CREATE TABLE cart_products (
    cart_id BIGINT NOT NULL,
    product_id BIGINT,
    quantity INTEGER,
    FOREIGN KEY (cart_id) REFERENCES cart(id)
);
```

#### User — O Caso com Objetos Aninhados Profundos

```java
@Data
@Entity
@Table(name = "users")
@JsonIgnoreProperties(ignoreUnknown = true)
public class User {
    @Id
    private Long id;
    private String email;
    private String username;
    private String password;

    @Embedded
    private Name name;

    @Embedded
    private Address address;

    private String phone;

    @Data
    @Embeddable
    public static class Name {
        private String firstname;
        private String lastname;
    }

    @Data
    @Embeddable
    public static class Address {
        private String city;
        private String street;
        private Integer number;
        private String zipcode;
        @Embedded
        private Geolocation geolocation;
    }

    @Data
    @Embeddable
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Geolocation {
        private String lat;
        @JsonProperty("long")
        @Column(name = "long_val")
        private String longitude;
    }
}
```

O JSON da API:
```json
{
  "id": 1,
  "email": "john@gmail.com",
  "username": "johnd",
  "password": "m38rmF$",
  "name": { "firstname": "john", "lastname": "doe" },
  "address": {
    "city": "kilcoole",
    "street": "new road",
    "number": 7682,
    "zipcode": "12926-3874",
    "geolocation": { "lat": "-37.3159", "long": "81.1496" }
  },
  "phone": "1-570-236-7033"
}
```

Este é o modelo mais complexo, com **três níveis de aninhamento** (User → Address → Geolocation). Todos são achatados em uma única tabela `users` usando `@Embedded`:

```
users
├── id, email, username, password, phone     ← campos diretos
├── firstname, lastname                       ← de Name (@Embedded)
├── city, street, number, zipcode             ← de Address (@Embedded)
└── lat, long_val                             ← de Geolocation (@Embedded dentro de @Embedded)
```

Destaque para `@JsonProperty("long")` e `@Column(name = "long_val")`: o campo `long` no JSON é uma palavra reservada em Java, então mapeamos o nome JSON com `@JsonProperty` e o nome da coluna com `@Column` para evitar conflitos com o SQL (onde `LONG` também pode ser reservado).

### 3. O Coração: As Rotas Camel

Aqui é onde a mágica acontece. A classe `FakeStoreRoute` estende `RouteBuilder` — a classe base do Camel para definir rotas usando a Java DSL:

```java
@Component
public class FakeStoreRoute extends RouteBuilder {

    @Override
    public void configure() throws Exception {

        ListJacksonDataFormat productListFormat = new ListJacksonDataFormat(Product.class);
        ListJacksonDataFormat cartListFormat = new ListJacksonDataFormat(Cart.class);
        ListJacksonDataFormat userListFormat = new ListJacksonDataFormat(User.class);

        // Rota para Products
        from("timer:productsTimer?period=60000&repeatCount=1")
            .routeId("fetchProducts")
            .to("https://fakestoreapi.com/products?bridgeEndpoint=true")
            .unmarshal(productListFormat)
            .split(body())
            .to("jpa:br.com.springcamel.model.Product")
            .log("Produto ${body.id} processado com sucesso");

        // Rota para Carts
        from("timer:cartsTimer?period=60000&repeatCount=1&delay=5000")
            .routeId("fetchCarts")
            .to("https://fakestoreapi.com/carts?bridgeEndpoint=true")
            .unmarshal(cartListFormat)
            .split(body())
            .to("jpa:br.com.springcamel.model.Cart")
            .log("Carrinho ${body.id} processado com sucesso");

        // Rota para Users
        from("timer:usersTimer?period=60000&repeatCount=1&delay=10000")
            .routeId("fetchUsers")
            .to("https://fakestoreapi.com/users?bridgeEndpoint=true")
            .unmarshal(userListFormat)
            .split(body())
            .to("jpa:br.com.springcamel.model.User")
            .log("Usuário ${body.id} processado com sucesso");
    }
}
```

Vamos dissecar cada etapa de uma rota:

#### Etapa 1: `from("timer:productsTimer?period=60000&repeatCount=1")`

O componente **timer** do Camel funciona como um agendador. Os parâmetros:
- `productsTimer` — nome lógico do timer (deve ser único)
- `period=60000` — intervalo entre execuções em milissegundos (60s)
- `repeatCount=1` — executa apenas **uma vez** (ideal para carga inicial de dados)

Para a rota de carrinhos, há um `delay=5000` (5 segundos) e para usuários `delay=10000` (10 segundos). Isso cria uma **execução escalonada** que evita sobrecarregar a API externa com requisições simultâneas:

```
t=0s   → fetchProducts inicia
t=5s   → fetchCarts inicia
t=10s  → fetchUsers inicia
```

#### Etapa 2: `.to("https://fakestoreapi.com/products?bridgeEndpoint=true")`

O componente **camel-http** faz uma requisição HTTP GET para a URL especificada. O parâmetro `bridgeEndpoint=true` é crucial: ele instrui o Camel a usar a URL exatamente como está, sem tentar resolver o hostname como um endpoint Camel interno.

Sem `bridgeEndpoint=true`, o Camel interpretaria `fakestoreapi.com` como o nome de um componente Camel, resultando em erro.

Após essa etapa, o **body** do Exchange contém o JSON bruto retornado pela API (uma String).

#### Etapa 3: `.unmarshal(productListFormat)`

O **unmarshal** é o processo de converter dados de um formato de transporte (JSON, XML, CSV) para objetos Java. O `ListJacksonDataFormat` é configurado com a classe alvo:

```java
ListJacksonDataFormat productListFormat = new ListJacksonDataFormat(Product.class);
```

Isso instrui o Jackson a deserializar o JSON como `List<Product>`. Após essa etapa, o body do Exchange contém uma `List<Product>` com todos os 20 produtos da API.

O fluxo de transformação:
```
String (JSON) → List<Product> (Java Objects)

"[{\"id\":1,\"title\":\"Backpack\",...}, ...]"  →  [Product{id=1, title="Backpack"}, ...]
```

#### Etapa 4: `.split(body())`

O **Splitter** é um dos EIPs mais utilizados. Ele pega a `List<Product>` e cria uma mensagem individual para cada elemento. Isso é essencial porque o componente JPA persiste **um objeto por vez**.

```
Antes do split:  1 mensagem contendo List<Product> com 20 itens
Depois do split: 20 mensagens, cada uma contendo 1 Product
```

Visualmente:
```
[Product1, Product2, ..., Product20]
            │ split
            ▼
Product1 ──▶ JPA persist ──▶ log
Product2 ──▶ JPA persist ──▶ log
   ...
Product20 ──▶ JPA persist ──▶ log
```

#### Etapa 5: `.to("jpa:br.com.springcamel.model.Product")`

O componente **camel-jpa** recebe o objeto Product do body e executa um `entityManager.persist()`. O nome completo da classe (FQCN) é necessário para que o Camel saiba qual EntityManager e transação utilizar.

Por baixo dos panos, o Camel:
1. Obtém o `EntityManager` do Spring
2. Inicia uma transação
3. Executa `entityManager.merge(product)` (merge ao invés de persist, para suportar upsert)
4. Faz commit da transação

#### Etapa 6: `.log("Produto ${body.id} processado com sucesso")`

O Camel possui uma linguagem de expressão chamada **Simple Language** que permite acessar propriedades do Exchange. `${body.id}` acessa o campo `id` do objeto que está no body da mensagem.

Saída no console:
```
Produto 1 processado com sucesso
Produto 2 processado com sucesso
...
Produto 20 processado com sucesso
```

### 4. Migrações com Flyway

O Flyway gerencia o versionamento do schema do banco de dados. O arquivo `V1__Create_tables.sql` é executado automaticamente na inicialização:

```sql
CREATE TABLE product (
    id BIGINT PRIMARY KEY,
    title VARCHAR(255),
    price DOUBLE PRECISION,
    description TEXT,
    category VARCHAR(255),
    image VARCHAR(255)
);

CREATE TABLE cart (
    id BIGINT PRIMARY KEY,
    user_id BIGINT,
    date VARCHAR(255)
);

CREATE TABLE cart_products (
    cart_id BIGINT NOT NULL,
    product_id BIGINT,
    quantity INTEGER,
    FOREIGN KEY (cart_id) REFERENCES cart(id)
);

CREATE TABLE users (
    id BIGINT PRIMARY KEY,
    email VARCHAR(255),
    username VARCHAR(255),
    password VARCHAR(255),
    firstname VARCHAR(255),
    lastname VARCHAR(255),
    city VARCHAR(255),
    street VARCHAR(255),
    number INTEGER,
    zipcode VARCHAR(255),
    lat VARCHAR(255),
    long_val VARCHAR(255),
    phone VARCHAR(255)
);
```

A convenção de nomenclatura `V1__Create_tables.sql` segue o padrão do Flyway:
- `V` — indica uma migration versionada
- `1` — número da versão (sequencial)
- `__` — separador duplo underscore
- `Create_tables` — descrição legível

O Flyway mantém uma tabela interna `flyway_schema_history` que registra quais migrations já foram aplicadas, garantindo que cada script rode apenas uma vez.

### 5. Dependências Maven

O `pom.xml` organiza as dependências em grupos lógicos:

```xml
<!-- Apache Camel -->
<dependency>
    <groupId>org.apache.camel.springboot</groupId>
    <artifactId>camel-spring-boot-starter</artifactId>    <!-- Core do Camel + auto-config -->
</dependency>
<dependency>
    <groupId>org.apache.camel.springboot</groupId>
    <artifactId>camel-http-starter</artifactId>            <!-- Componente HTTP -->
</dependency>
<dependency>
    <groupId>org.apache.camel.springboot</groupId>
    <artifactId>camel-jackson-starter</artifactId>         <!-- Unmarshal JSON -->
</dependency>
<dependency>
    <groupId>org.apache.camel.springboot</groupId>
    <artifactId>camel-jpa-starter</artifactId>             <!-- Persistência JPA -->
</dependency>
```

Cada starter do Camel registra automaticamente o componente correspondente no CamelContext do Spring, eliminando configuração manual.

### 6. Docker: Build Multi-Stage

O `Dockerfile` utiliza **multi-stage build** para otimizar o tamanho da imagem final:

```dockerfile
# Estágio 1: Build com Maven
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn clean package -DskipTests

# Estágio 2: Runtime apenas com JRE
FROM eclipse-temurin:21-jdk-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
```

O primeiro estágio compila o projeto (imagem ~800MB com Maven + JDK). O segundo estágio copia apenas o JAR final para uma imagem Alpine leve (~300MB). O resultado é uma imagem de produção significativamente menor.

O `docker-compose.yml` orquestra a aplicação e o banco:

```yaml
services:
  app:
    build: .
    ports:
      - "8080:8080"
    env_file:
      - .env
    environment:
      - SPRING_DATASOURCE_URL=jdbc:postgresql://postgres:5432/${DB_NAME}
    depends_on:
      - postgres

  postgres:
    image: postgres:15
    environment:
      - POSTGRES_USER=${DB_USERNAME}
      - POSTGRES_PASSWORD=${DB_PASSWORD}
      - POSTGRES_DB=${DB_NAME}
    volumes:
      - postgres-data:/var/lib/postgresql/data
```

Note que a URL do datasource usa `postgres` (nome do serviço) como hostname — o Docker Compose cria uma rede interna onde os serviços se resolvem pelo nome.

---

## Fluxo Completo de Execução

Quando a aplicação inicia, a sequência de eventos é:

```
1. SpringCamelApplication.main()
   └── Dotenv carrega variáveis do .env

2. Spring Boot inicializa
   ├── DataSource configurado (PostgreSQL)
   ├── Flyway executa V1__Create_tables.sql
   ├── JPA/Hibernate valida as entidades
   └── CamelContext inicializa

3. CamelContext detecta FakeStoreRoute (@Component)
   └── Registra 3 rotas: fetchProducts, fetchCarts, fetchUsers

4. Timers disparam as rotas:
   ├── t=0s:  fetchProducts
   │   ├── GET https://fakestoreapi.com/products
   │   ├── JSON → List<Product> (20 itens)
   │   ├── Split → 20 mensagens individuais
   │   └── JPA persist × 20
   │
   ├── t=5s:  fetchCarts
   │   ├── GET https://fakestoreapi.com/carts
   │   ├── JSON → List<Cart> (7 itens)
   │   ├── Split → 7 mensagens individuais
   │   └── JPA persist × 7 (+ cart_products)
   │
   └── t=10s: fetchUsers
       ├── GET https://fakestoreapi.com/users
       ├── JSON → List<User> (10 itens)
       ├── Split → 10 mensagens individuais
       └── JPA persist × 10

5. Aplicação fica ativa na porta 8080
   └── repeatCount=1 garante que as rotas não re-executam
```

---

## Por que Apache Camel e não código manual?

Você poderia argumentar: "Eu consigo fazer isso com um `@PostConstruct`, um `RestTemplate` e um `repository.saveAll()`". E estaria certo — para este caso simples. Mas considere os cenários de evolução:

| Cenário | Sem Camel | Com Camel |
|---|---|---|
| Adicionar retry em caso de falha HTTP | Implementar loop + try/catch | `.errorHandler(defaultErrorHandler().maximumRedeliveries(3))` |
| Adicionar um filtro (só produtos > R$50) | if/else no meio do código | `.filter(simple("${body.price} > 50"))` |
| Enviar para Kafka após persistir | Adicionar KafkaTemplate + config | `.to("kafka:products-topic")` |
| Transformar dados antes de salvar | Criar classe de mapeamento | `.process(exchange -> { ... })` |
| Agendar execução via Cron | Adicionar @Scheduled + lógica | `from("cron:tab?schedule=0+0/5+*+*+*+?")` |
| Adicionar circuit breaker | Implementar com Resilience4j | `.circuitBreaker().to(...)` |

O Camel transforma problemas de integração complexos em **composições declarativas** de padrões bem testados.

---

## Conclusão

Este projeto demonstra como o Apache Camel simplifica integrações que, de outra forma, exigiriam código boilerplate significativo. A combinação com Spring Boot proporciona auto-configuração, enquanto o Flyway garante consistência do schema e o Docker viabiliza deploy reproduzível.

Os pontos-chave para levar:
- O Camel implementa EIPs como blocos de construção composíveis
- A Java DSL permite definir pipelines de integração de forma fluente e legível
- Componentes como `camel-http`, `camel-jackson` e `camel-jpa` eliminam código de infraestrutura
- O padrão Timer → HTTP → Unmarshal → Split → JPA é reutilizável para qualquer API REST
- A arquitetura é extensível — adicionar novos endpoints, transformações ou destinos requer mudanças mínimas

O código completo está disponível no repositório e pode ser executado com um simples `docker-compose up --build`.

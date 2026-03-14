# Spring Boot + Apache Camel: FakeStoreAPI Integration

Este projeto é uma aplicação Spring Boot que utiliza o **Apache Camel** para consumir dados de uma API REST externa (FakeStoreAPI), realizar o processamento e persistir as informações em um banco de dados **PostgreSQL**. O gerenciamento do esquema do banco de dados é feito através do **Flyway**.

## 🚀 Funcionalidades

- **Consumo de APIs REST e SOAP**: Integração com a FakeStoreAPI (REST) e CountryInfoService (SOAP).
- **Apache Camel Routes**: Utilização do Camel para orquestração de rotas, transformações de dados (unmarshal JSON) e persistência JPA.
- **Persistência de Dados**: Armazenamento automático no PostgreSQL utilizando Spring Data JPA.
- **Migrações com Flyway**: Controle de versão do banco de dados de forma automatizada.
- **Configuração via .env**: Gerenciamento de variáveis de ambiente simplificado para desenvolvimento local e Docker.
- **Docker Ready**: Configuração completa com `Dockerfile` e `docker-compose.yml`.
- **Kubernetes Ready**: Manifestos para orquestração da aplicação e banco de dados em clusters Kubernetes.
- **Terraform Multicloud**: Infraestrutura como Código (IaC) para provisionar clusters Kubernetes na GCP (GKE), AWS (EKS) e Azure (AKS).

## 🛠️ Tecnologias Utilizadas

- **Java 21**
- **Spring Boot 3.5.11**
- **Apache Camel 4.8.0** (camel-spring-boot, camel-http, camel-jackson, camel-jpa, camel-jaxb)
- **PostgreSQL**
- **Flyway** (Migrations)
- **Lombok**
- **Dotenv Java**
- **Maven**
- **Kubernetes** (ConfigMap, Secret, PVC, Deployment, Service)
- **Terraform** (GCP, AWS, Azure)

## 📋 Pré-requisitos

Antes de começar, você precisará ter instalado em sua máquina:
- [JDK 21](https://www.oracle.com/java/technologies/downloads/#java21)
- [Maven 3.x](https://maven.apache.org/download.cgi)
- [Docker](https://www.docker.com/products/docker-desktop/) (opcional, para rodar via containers)
- [PostgreSQL](https://www.postgresql.org/download/) (caso prefira rodar localmente fora do Docker)
- [Kubectl](https://kubernetes.io/docs/tasks/tools/) e [Minikube](https://minikube.sigs.k8s.io/docs/start/) / [Kind](https://kind.sigs.k8s.io/docs/user/quick-start/) (opcional, para rodar via Kubernetes)
- [Terraform](https://www.terraform.io/downloads.html) (opcional, para provisionar infraestrutura em nuvem)

## ⚙️ Configuração

O projeto utiliza um arquivo `.env` para carregar as variáveis de ambiente necessárias. Crie um arquivo chamado `.env` na raiz do projeto com o seguinte conteúdo (ajuste conforme necessário):

```env
DB_HOST=localhost
DB_PORT=5432
DB_NAME=spring_camel
DB_USERNAME=seu_usuario
DB_PASSWORD=sua_senha
DB_URL=jdbc:postgresql://localhost:5432/spring_camel
```

As variáveis acima são referenciadas no arquivo `src/main/resources/application.yml`.

## 🏃 Como Rodar

### Opção 1: Via Maven (Local)

1. Certifique-se de que o PostgreSQL está rodando e o banco de dados especificado no `.env` foi criado.
2. Compile e execute o projeto:

```bash
./mvnw clean install
./mvnw spring-boot:run
```

### Opção 2: Via Docker Compose

O projeto já possui configuração para orquestrar a aplicação e o banco de dados PostgreSQL.

1. Na raiz do projeto, execute:

```bash
docker-compose up --build
```

Isso iniciará:
- Um container PostgreSQL na porta `5432`.
- A aplicação Spring Boot na porta `8080`.

## 📂 Estrutura das Rotas Camel

As rotas estão definidas nas classes `FakeStoreRoute` e `CountrySoapRoute`, executando as seguintes ações ao iniciar a aplicação:

1.  **Produtos (`fetchProducts`)**: Consome `https://fakestoreapi.com/products`, converte o JSON para objetos `Product` e salva no banco.
2.  **Carrinhos (`fetchCarts`)**: Consome `https://fakestoreapi.com/carts` com um pequeno atraso inicial, converte para objetos `Cart` (incluindo a lista interna de produtos) e salva no banco.
3.  **Usuários (`fetchUsers`)**: Consome `https://fakestoreapi.com/users` com atraso inicial, mapeia endereços e geolocalização embutidos e salva no banco.
4.  **Países (`fetchCountriesSoap`)**: Consome um serviço SOAP (`http://webservices.oorsprong.org/websamples.countryinfo/CountryInfoService.wso`), processa o XML usando XPath com Namespaces e persiste os objetos `Country` no banco.

As rotas utilizam o componente `timer` para serem acionadas automaticamente após a subida do contexto do Spring.

## 🗄️ Banco de Dados

As migrações do Flyway estão localizadas em `src/main/resources/db/migration/`.

As tabelas criadas são:
- `product`: Armazena os dados dos produtos.
- `cart`: Armazena as informações básicas do carrinho.
- `cart_products`: Tabela de relacionamento para a lista de produtos dentro de cada carrinho (ElementCollection).
- `users`: Armazena os dados dos usuários, incluindo campos de nome, endereço e geolocalização.
- `countries`: Armazena os dados dos países (Código ISO e Nome).

## 🧪 Testes

Para rodar os testes de carga de contexto e integridade:

```bash
./mvnw test
```

### Opção 3: Via Kubernetes (Minikube / Kind)

Os manifestos do Kubernetes estão localizados no diretório `k8s/`.

1. Aplique as configurações e segredos:
```bash
kubectl apply -f k8s/postgres-config.yaml
```

2. Inicie o banco de dados PostgreSQL:
```bash
kubectl apply -f k8s/postgres-deployment.yaml
```

3. (Opcional) Construa a imagem da aplicação localmente (se estiver usando Minikube):
```bash
eval $(minikube docker-env)
docker build -t spring-camel-app:latest .
```

4. Inicie a aplicação Spring Camel:
```bash
kubectl apply -f k8s/app-deployment.yaml
```

5. Acesse a aplicação:
Se estiver usando Minikube:
```bash
minikube service spring-camel-app
```

### Opção 4: Via Terraform (GCP / AWS / Azure)

O projeto fornece configurações do Terraform para provisionar clusters Kubernetes gerenciados nos principais provedores de nuvem.

#### Google Cloud Platform (GKE)
1. Acesse o diretório: `cd terraform/gcp`
2. Inicialize e aplique:
```bash
terraform init
terraform apply -var="project_id=seu-projeto-id"
```

#### Amazon Web Services (EKS)
1. Acesse o diretório: `cd terraform/aws`
2. Inicialize e aplique:
```bash
terraform init
terraform apply
```

#### Microsoft Azure (AKS)
1. Acesse o diretório: `cd terraform/azure`
2. Inicialize e aplique:
```bash
terraform init
terraform apply
```

*Nota: Após provisionar o cluster, você deve configurar o `kubectl` para apontar para o novo cluster e aplicar os manifestos da pasta `k8s/`.*

---
Desenvolvido como um exemplo de integração entre Spring Boot e Apache Camel.
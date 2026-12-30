# E-commerce Microservices Backend

![Java](https://img.shields.io/badge/Java-21-orange)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-4.x-6DB33F?logo=springboot&logoColor=white)
![Spring Cloud](https://img.shields.io/badge/Spring%20Cloud-2025.1%20%7C%202026.0-6DB33F?logo=spring&logoColor=white)
![Apache Kafka](https://img.shields.io/badge/Apache%20Kafka-KRaft-231F20?logo=apachekafka&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![MongoDB](https://img.shields.io/badge/MongoDB-47A248?logo=mongodb&logoColor=white)
![Keycloak](https://img.shields.io/badge/Keycloak-24-4D4D4D?logo=keycloak&logoColor=white)
![Docker](https://img.shields.io/badge/Docker%20Compose-2496ED?logo=docker&logoColor=white)

An e-commerce backend built as independently runnable Spring Boot services. It covers customers, a product catalog with stock control, orders, payments, and email notifications.

Placing an order calls the customer, product and payment services synchronously over REST. Confirmation emails are handled asynchronously through Kafka.

## Contents

- [Highlights](#highlights)
- [Architecture](#architecture)
- [Services](#services)
- [Order flow](#order-flow)
- [Data model](#data-model)
- [Events](#events)
- [Security](#security)
- [API reference](#api-reference)
- [Tech stack](#tech-stack)
- [Getting started](#getting-started)
- [Project structure](#project-structure)
- [Known limitations and roadmap](#known-limitations-and-roadmap)

## Highlights

- **Database per service:** PostgreSQL for products, orders and payments; MongoDB for customers and notifications.
- **API gateway:** one entry point, with routes resolved through Eureka and client-side load balancing.
- **OAuth2 / JWT security:** the gateway is a resource server that validates tokens issued by Keycloak.
- **Event-driven notifications:** the order and payment services publish to Kafka; the notification service stores each event and sends a Thymeleaf HTML email.
- **Saga with compensation:** if an order fails after stock is deducted, the order service releases the stock and marks the order as cancelled.
- **Centralized configuration:** Spring Cloud Config Server holds the settings for the gateway, discovery and business services.
- **Versioned schema:** Flyway creates and seeds the product database.
- **Distributed tracing:** Zipkin support in the gateway and the customer, product, order and payment services.
- **Validation errors by field:** Bean Validation with a global exception handler in the customer, product and order services.

## Architecture

![Microservice architecture: a client gets a token from Keycloak and calls the API gateway, which routes to the customer, product, order and payment services. Each has its own database. The order and payment services publish to Kafka, and the notification service consumes the events, stores them and sends email.](diagram.png)

Not shown: the Config Server supplies settings to the services at startup, Eureka handles service discovery, and Zipkin collects traces.

## Services

| Service | Port | Responsibility | Storage |
|---|---:|---|---|
| [API Gateway](services/api-gateway) | 8222 | Routing, load balancing, JWT validation | None |
| [Config Server](services/config-server) | 8888 | Serves configuration from its classpath | None |
| [Discovery](services/discovery) | 8761 | Eureka service registry | None |
| [Customer](services/customer-service) | 8090 | Customer CRUD with embedded address | MongoDB `customer_db` |
| [Product](services/product-service/product) | 8050 | Catalog, categories, stock deduction | PostgreSQL `productdb` |
| [Order](services/order-service) | 8070 | Order orchestration, order lines | PostgreSQL `order-db` |
| [Payment](services/payment-service) | 8060 | Payment records | PostgreSQL `payment-db` |
| [Notification](services/notification-service) | 8040 | Kafka consumers, email | MongoDB `notification-db` |

## Order flow

The order service calls the other services through the gateway. The gateway is left out here to keep the sequence readable.

```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant Order as Order Service
    participant Customer as Customer Service
    participant Product as Product Service
    participant Payment as Payment Service
    participant Kafka
    participant Notification as Notification Service
    participant Mail as MailDev

    Client->>Order: POST /api/v1/orders
    Order->>Customer: GET /customers/{id} (OpenFeign)
    Customer-->>Order: Customer details
    Order->>Product: POST /products/purchase (RestTemplate)
    Product->>Product: Check and deduct stock
    Product-->>Order: Purchased products
    Order->>Order: Calculate total, save order (PENDING) and lines
    Order->>Payment: POST /payments (OpenFeign)
    Payment->>Payment: Save payment
    Payment-)Kafka: payment-topic
    Payment-->>Order: Payment ID
    Order->>Order: Mark order CONFIRMED
    Order-)Kafka: order-topic
    Order-->>Client: Order ID

    Note over Kafka,Mail: Asynchronous, once per event
    Kafka-)Notification: Order or payment confirmation
    Notification->>Notification: Save notification
    Notification->>Mail: Send HTML email
```

### When a step fails

Each service commits its own step, so a single database transaction cannot cover the whole order. The order service coordinates a saga instead: if saving the order or taking the payment fails, it undoes the stock deduction.

```mermaid
sequenceDiagram
    actor Client
    participant Order as Order Service
    participant Product as Product Service
    participant Payment as Payment Service

    Note over Order,Product: Stock deducted, order saved as PENDING
    Order->>Payment: POST /payments
    Payment--xOrder: Error or timeout
    Order->>Product: POST /products/release
    Product->>Product: Return quantities to stock
    Product-->>Order: 204 No Content
    Order->>Order: Mark order CANCELLED
    Order-->>Client: 502 Bad Gateway
```

| Order status | Meaning |
|---|---|
| `PENDING` | Saved, payment not completed yet |
| `CONFIRMED` | Payment completed |
| `CANCELLED` | A step failed and the stock was released |
| `COMPENSATION_FAILED` | A step failed and the stock could not be released; needs manual correction |

An unknown customer, an unknown product or insufficient stock is rejected with a 400 and the reason, before any order is saved.

Cancelled orders are kept as a record of the failed attempt. Once payment succeeds, a failure to publish the confirmation is logged and does not cancel the order.

## Data model

Each service owns its data, so there are no foreign keys between databases. References across services, such as `customer_id` on an order, are plain IDs.

### Relational databases (PostgreSQL)

**Product Service (`productdb`)**

```mermaid
erDiagram
    CATEGORY ||--o{ PRODUCT : contains
    CATEGORY {
        integer id PK
        varchar name
        varchar description
    }
    PRODUCT {
        integer id PK
        varchar name
        varchar description
        double available_quantity
        numeric price
        integer category_id FK
    }
```

**Order Service (`order-db`)**

```mermaid
erDiagram
    CUSTOMER_ORDER ||--o{ ORDER_LINE : has
    CUSTOMER_ORDER {
        integer id PK
        varchar reference
        numeric total_amount
        varchar payment_method
        varchar customer_id "Customer Service ID"
        varchar status
        timestamp created_date
        timestamp last_modified_date
    }
    ORDER_LINE {
        integer id PK
        integer order_id FK
        integer product_id "Product Service ID"
        double quantity
    }
```

**Payment Service (`payment-db`)**

```mermaid
erDiagram
    PAYMENT {
        integer id PK
        numeric amount
        varchar payment_method
        integer order_id "Order Service ID"
    }
```

### Document databases (MongoDB)

These diagrams show embedded documents, not separate collections.

**Customer Service (`customer_db`)**

```mermaid
erDiagram
    CUSTOMER ||--o| ADDRESS : embeds
    CUSTOMER {
        string id PK
        string firstName
        string lastName
        string email
    }
    ADDRESS {
        string street
        string houseNumber
        string zipCode
    }
```

**Notification Service (`notification-db`)**

Each notification embeds one confirmation, matching its type.

```mermaid
erDiagram
    NOTIFICATION ||--o| ORDER_CONFIRMATION : embeds
    NOTIFICATION ||--o| PAYMENT_CONFIRMATION : embeds
    ORDER_CONFIRMATION ||--|| CUSTOMER_SNAPSHOT : embeds
    ORDER_CONFIRMATION ||--|{ PRODUCT_SNAPSHOT : embeds
    NOTIFICATION {
        string id PK
        string notificationType
        datetime notificationDate
    }
    ORDER_CONFIRMATION {
        string orderReference
        decimal totalAmount
        string paymentMethod
    }
    PAYMENT_CONFIRMATION {
        string orderReference
        decimal amount
        string paymentMethod
        string customerFirstName
        string customerLastName
        string customerEmail
    }
    CUSTOMER_SNAPSHOT {
        string id
        string firstName
        string lastName
        string email
    }
    PRODUCT_SNAPSHOT {
        int productId
        string name
        string description
        decimal price
        double quantity
    }
```

## Events

| Topic | Producer | Consumer | Result |
|---|---|---|---|
| `payment-topic` | Payment Service | Notification Service | Stored, then payment confirmation email |
| `order-topic` | Order Service | Notification Service | Stored, then order confirmation email |

Messages are JSON. Kafka type mappings (`orderConfirmation`, `paymentConfirmation`) let the producer and consumer use their own classes without sharing a library.

## Security

The gateway requires a valid JWT on every route except `/eureka/**`. It trusts the issuer `http://localhost:9098/realms/ecommerce`.

When an order is placed, the order service forwards the caller's token on its own calls through the gateway.

Authentication happens only at the gateway. The individual service ports are unprotected, so they should not be reachable from outside in a real deployment.

## API reference

Base URL through the gateway: `http://localhost:8222`. Send `Authorization: Bearer <token>` with each request.

| Method | Path | Description |
|---|---|---|
| `POST` | `/api/v1/customers` | Create a customer |
| `PUT` | `/api/v1/customers` | Update a customer (ID in the body) |
| `GET` | `/api/v1/customers` | List customers |
| `GET` | `/api/v1/customers/{customer-id}` | Get a customer |
| `GET` | `/api/v1/customers/exits/{customer-id}` | Check whether a customer exists (path is spelled `exits`) |
| `DELETE` | `/api/v1/customers/{customer-id}` | Delete a customer |
| `POST` | `/api/v1/products` | Create a product |
| `GET` | `/api/v1/products` | List products |
| `GET` | `/api/v1/products/{product-id}` | Get a product |
| `POST` | `/api/v1/products/purchase` | Deduct stock for a list of products |
| `POST` | `/api/v1/products/release` | Return stock for a list of products (used by the saga) |
| `POST` | `/api/v1/orders` | Place an order |
| `GET` | `/api/v1/orders` | List orders |
| `GET` | `/api/v1/orders/{order-id}` | Get an order |
| `GET` | `/api/v1/order-lines/order/{order-id}` | List the lines of an order |
| `POST` | `/api/v1/payments` | Record a payment |

<details>
<summary>Example: create a customer</summary>

```json
{
  "firstName": "Alex",
  "lastName": "Morgan",
  "email": "alex.morgan@example.com",
  "address": {
    "street": "Main Street",
    "houseNumber": "10",
    "zipCode": "10001"
  }
}
```

</details>

<details>
<summary>Example: place an order</summary>

Product `1` is part of the seed data. Use the ID returned when you created the customer.

```json
{
  "reference": "ORDER-1001",
  "paymentMethod": "CREDIT_CARD",
  "customerId": "<customer-id>",
  "products": [
    { "productId": 1, "quantity": 1 }
  ]
}
```

`paymentMethod` accepts `PAYPAL`, `CREDIT_CARD`, `DEBIT_CARD` or `CASH_ON_DELIVERY`. The order service calculates the total from the current product prices.

</details>

<details>
<summary>Example: create a product</summary>

Category `1` is part of the seed data. The response is the new product's ID.

```json
{
  "name": "Compact keyboard",
  "description": "Compact mechanical keyboard",
  "availableQuantity": 10,
  "price": 89.99,
  "categoryId": 1
}
```

</details>

## Tech stack

| Area | Technology |
|---|---|
| Language and build | Java 21 (Payment Service targets 17), Maven Wrapper |
| Framework | Spring Boot 4, Spring MVC, Spring WebFlux (gateway) |
| Microservices | Spring Cloud Gateway, Config, Netflix Eureka, OpenFeign |
| Persistence | Spring Data JPA, Hibernate, Flyway, Spring Data MongoDB |
| Messaging | Apache Kafka, Spring Kafka |
| Security | Spring Security OAuth2 Resource Server, Keycloak |
| Email | Spring Mail, Thymeleaf, MailDev |
| Tracing | Zipkin |
| Local infrastructure | Docker Compose |

## Getting started

### Prerequisites

- JDK 21 or later
- Docker with Docker Compose

### 1. Start the infrastructure

```bash
git clone https://github.com/LakshanMa/E-commerceApp_Microservices.git
cd E-commerceApp_Microservices
docker compose up -d postgresql mongodb kafka mail-dev keycloak zipkin
```

### 2. Create the databases

Compose creates a PostgreSQL user named `lakshan`, but the services connect as `postgres`. Create that role and the three databases once:

```bash
docker exec ms_pg_sql psql -U lakshan -d lakshan -c "CREATE ROLE postgres WITH LOGIN SUPERUSER PASSWORD 'lakshan'"
docker exec ms_pg_sql createdb -U lakshan -O postgres productdb
docker exec ms_pg_sql createdb -U lakshan -O postgres order-db
docker exec ms_pg_sql createdb -U lakshan -O postgres payment-db
```

Flyway creates the product tables and loads 5 categories and 22 products. Hibernate creates the order and payment tables.

### 3. Set up Keycloak

1. Open `http://localhost:9098` and sign in with `admin` / `admin`.
2. Create a realm named `ecommerce`.
3. Create a client, turn on **Client authentication** and **Service accounts roles**, and copy its secret.

### 4. Start the services

Run each service in its own terminal, in this order:

1. `config-server`
2. `discovery`
3. `customer-service`, `product-service/product`, `payment-service`, `notification-service`
4. `order-service`
5. `api-gateway`

```bash
cd services/config-server
./mvnw spring-boot:run        # Windows: .\mvnw.cmd spring-boot:run
```

### 5. Call the API

Request a token, then use it. In Bash:

```bash
TOKEN=$(curl -s http://localhost:9098/realms/ecommerce/protocol/openid-connect/token \
  -d grant_type=client_credentials \
  -d client_id=<client-id> \
  -d client_secret=<client-secret> | sed 's/.*"access_token":"\([^"]*\)".*/\1/')

curl http://localhost:8222/api/v1/products -H "Authorization: Bearer $TOKEN"
```

### Local dashboards

| Tool | URL |
|---|---|
| Eureka | http://localhost:8761 |
| Keycloak | http://localhost:9098 |
| MailDev inbox | http://localhost:1080 |
| Zipkin | http://localhost:9411 |
| pgAdmin (optional) | http://localhost:5050 |
| Mongo Express (optional) | http://localhost:8081 |

Start the optional tools with `docker compose up -d pgadmin mongo-express`.

The credentials in this repository are for local development only.

## Project structure

```text
.
├── docker-compose.yml
├── PROJECT_GUIDE.md
└── services
    ├── api-gateway
    ├── config-server
    │   └── src/main/resources/configurations   # per-service settings
    ├── customer-service
    ├── discovery
    ├── notification-service
    ├── order-service
    ├── payment-service
    └── product-service/product
        └── src/main/resources/db/migration     # Flyway scripts
```

[PROJECT_GUIDE.md](PROJECT_GUIDE.md) covers the design and configuration in more detail.

## Known limitations and roadmap

- [ ] Add timeouts, retries and a circuit breaker for calls between services. If the customer or product service is down, placing an order returns a generic 500.
- [ ] Give the order service its own client credentials. It forwards the caller's token today, so a token that expires partway through an order can block the stock release.
- [ ] Make the saga durable. Compensation runs in memory, so a crash midway or a payment that succeeds after a timeout still needs manual correction.
- [ ] Integrate a payment provider. The payment service only records payments today.
- [ ] Add unit, integration and end-to-end tests. Only the order and product services have unit tests; the other services have a context-load test.
- [ ] Containerize the services, import the Keycloak realm automatically, and move credentials out of the repository.
- [ ] Use the same Spring Boot and Spring Cloud versions in every module.

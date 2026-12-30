# E-commerce Microservices Project Guide

## 1. Purpose and scope

This repository implements a small e-commerce backend as independently runnable Spring Boot services. The code covers customer and catalog management, inventory reservation during order creation, payment recording, and asynchronous order/payment notifications by Kafka and email.

There is no separate formal requirements document in the repository. The functional requirements below are therefore a description of behavior represented by the current code, not a claim that an external product specification was supplied.

## 2. Functional requirements represented in the code

1. **Customer management**
   - Create, update, retrieve, list, check existence of, and delete customers.
   - Customer data is stored in MongoDB; address data is optional.
   - First name, last name, and a valid email are required on customer requests.
2. **Product catalog and inventory**
   - Create a product, list products, retrieve one product, and purchase/reserve quantities.
   - Products and categories are stored in PostgreSQL.
   - Product purchase verifies product IDs and available quantities, then decreases inventory.
3. **Order management**
   - Accept an order with a customer ID, payment method, amount, reference, and one or more product/quantity entries.
   - Verify the customer, request inventory purchase, persist the order and order lines, call the payment service, then publish an order confirmation.
   - Retrieve orders individually or as a list.
4. **Payment processing**
   - Accept a payment request, persist a payment record, and publish a payment confirmation.
   - The current payment service records payment data; no external payment processor is integrated in the repository.
5. **Notifications**
   - Consume payment and order confirmation messages from Kafka.
   - Store notification records in MongoDB and render payment/order email templates using Thymeleaf.
   - Send email through the configured SMTP host (MailDev for local development).
6. **Service infrastructure**
   - Use a Spring Cloud Config Server for centralized YAML configuration.
   - Register/discover services through Eureka.
   - Route external API calls through Spring Cloud Gateway.
   - Require a JWT at the gateway for requests other than the explicitly permitted Eureka path.

## 3. Architecture and request flow

```text
Client
  |
  v
API Gateway :8222  ---- JWT validation (Keycloak issuer configured locally)
  |                         |
  +---- Eureka discovery ---+---- Config Server :8888
  |
  +--> Customer Service :8090 ---- MongoDB
  +--> Product Service  :8050 ---- PostgreSQL / Flyway
  +--> Order Service    :8070 ---- PostgreSQL
             |    \
             |     +-- Feign --> Customer Service (via gateway URL)
             |     +-- REST  --> Product Service (via gateway URL)
             |     +-- Feign --> Payment Service (via gateway URL)
             |
             +-- Kafka: order-topic
                         |
Payment Service :8060 --+-- Kafka: payment-topic
                         v
                 Notification Service :8040
                   |             |
                   +--> MongoDB  +--> MailDev SMTP :1025
                                      MailDev UI :1080
```

Order creation is a synchronous orchestration followed by asynchronous notification:

1. Order Service looks up the customer.
2. It asks Product Service to purchase the requested quantities.
3. It saves the order and order lines.
4. It calls Payment Service, which saves a payment and publishes `payment-topic`.
5. Order Service publishes `order-topic`.
6. Notification Service consumes both events, saves notification records, and sends the matching email.

These operations span separate services and databases, so Order Service coordinates them as a saga. The order is saved as `PENDING` and becomes `CONFIRMED` after payment. If saving the order or taking the payment fails, Order Service calls `POST /api/v1/products/release` to return the stock and marks the order `CANCELLED`, or `COMPENSATION_FAILED` if the stock could not be released. A payment failure returns 502. Failure to publish the order confirmation is logged and does not cancel a paid order.

## 4. Services

| Service | Module path | Default port | Main responsibility and storage |
|---|---|---:|---|
| API Gateway | `services/api-gateway` | 8222 | WebFlux gateway, route table, JWT resource-server checks |
| Config Server | `services/config-server` | 8888 | Serves native configuration from `src/main/resources/configurations` |
| Discovery / Eureka | `services/discovery` | 8761 | Eureka service registry |
| Customer Service | `services/customer-service` | 8090 | Customer CRUD, MongoDB database `customer_db` |
| Product Service | `services/product-service/product` | 8050 | Product/category catalog, inventory, PostgreSQL database `productdb` |
| Order Service | `services/order-service` | 8070 | Orders/order lines, PostgreSQL database `order-db`; Feign/REST clients and Kafka producer |
| Payment Service | `services/payment-service` | 8060 | Payment records, PostgreSQL database `payment-db`; Kafka producer |
| Notification Service | `services/notification-service` | 8040 | Kafka consumers, MongoDB database `notification-db`, email templates and SMTP |

Service ports and externalized database/broker settings are declared in the Config Server YAML. Most services have a local `application.yml` that sets the application name and imports `optional:configserver:http://localhost:8888`.

## 5. HTTP API

### Gateway routes

The configured gateway routes preserve the incoming path and use Eureka load balancing:

| Path | Target service |
|---|---|
| `/api/v1/customers/**` | `CUSTOMER-SERVICE` |
| `/api/v1/orders/**` | `ORDER-SERVICE` |
| `/api/v1/order-lines/**` | `ORDER-SERVICE` |
| `/api/v1/products/**` | `PRODUCT-SERVICE` |
| `/api/v1/payments/**` | `PAYMENT-SERVICE` |

The gateway is configured to use Spring Cloud Gateway's WebFlux property namespace (`spring.cloud.gateway.server.webflux`) and `lb://SERVICE-ID` URIs. Requests require a valid JWT according to the configured Keycloak issuer; direct service ports do not pass through gateway security.

### Endpoints

| Method | Path | Service | Behavior |
|---|---|---|---|
| `POST` | `/api/v1/customers` | Customer | Create; response is the new customer ID |
| `PUT` | `/api/v1/customers` | Customer | Update by `id`; returns accepted |
| `GET` | `/api/v1/customers` | Customer | List customers |
| `GET` | `/api/v1/customers/{customer-id}` | Customer | Fetch one customer |
| `GET` | `/api/v1/customers/exits/{customer-id}` | Customer | Return whether the customer exists (`exits` is the current route spelling) |
| `DELETE` | `/api/v1/customers/{customer-id}` | Customer | Delete; returns accepted |
| `POST` | `/api/v1/products` | Product | Create product; response is product ID |
| `GET` | `/api/v1/products` | Product | List products |
| `GET` | `/api/v1/products/{product-id}` | Product | Fetch one product |
| `POST` | `/api/v1/products/purchase` | Product | Decrease stock for a list of product/quantity requests |
| `POST` | `/api/v1/products/release` | Product | Return stock for a list of product/quantity requests; returns no content |
| `POST` | `/api/v1/orders` | Order | Create an order; response is order ID |
| `GET` | `/api/v1/orders` | Order | List orders |
| `GET` | `/api/v1/orders/{order-id}` | Order | Fetch one order |
| `GET` | `/api/v1/order-lines/order/{order-id}` | Order | List the lines of an order |
| `POST` | `/api/v1/payments` | Payment | Create payment; response is payment ID |

### Example requests

Create a customer:

```json
{
  "firstName": "Alex",
  "lastName": "Morgan",
  "email": "alex.morgan@example.com",
  "address": {
    "street": "1 Main Street",
    "houseNumber": "10",
    "zipCode": "10001"
  }
}
```

Create an order:

```json
{
  "reference": "ORDER-1001",
  "amount": 129.98,
  "paymentMethod": "CREDIT_CARD",
  "customerId": "CUSTOMER_ID",
  "products": [
    {
      "productId": 1,
      "quantity": 1
    }
  ]
}
```

Supported payment methods in the order/payment DTOs are `PAYPAL`, `CREDIT_CARD`, `DEBIT_CARD`, and `CASH_ON_DELIVERY`.

Create a product (the current request DTO requires an ID as well as the other listed values):

```json
{
  "id": 501,
  "name": "Example keyboard",
  "description": "Compact mechanical keyboard",
  "availableQuantity": 10,
  "price": 89.99,
  "categoryId": 1
}
```

Send JSON requests with `Content-Type: application/json`. Gateway requests additionally need `Authorization: Bearer <JWT>`.

## 6. Data and messaging

### PostgreSQL

- Product Service uses Flyway migrations in `services/product-service/product/src/main/resources/db/migration` to create category/product tables and insert seed catalog data.
- Product Service is configured with Hibernate `ddl-auto: validate`, so the Flyway schema must exist and match the entities.
- Order and Payment Service currently use Hibernate `ddl-auto: update`.
- The databases used by the services are `productdb`, `order-db`, and `payment-db`.

### MongoDB

- Customer Service stores customer records in `customer_db`.
- Notification Service stores notification records in `notification-db`.
- Both configurations use MongoDB's `admin` authentication database.

### Kafka

- Broker address for locally run services: `localhost:9092`.
- `payment-topic` is produced by Payment Service and consumed by Notification Service.
- `order-topic` is produced by Order Service and consumed by Notification Service.
- Kafka is configured as a single-node KRaft broker in Docker Compose; ZooKeeper remains in the Compose file but is not used by the current Kafka service.
- JSON type mappings translate producer event type names to the consumer-side DTO classes. Keep these mappings synchronized with the actual package names.

### Email

- Notification Service uses `payment-confirmation.html` and `order-confirmation.html`.
- SMTP is configured for `localhost:1025`; the MailDev web UI is exposed on port `1080`.
- These are local-development settings, not a production email-provider configuration.

## 7. Technology and build

- Java: Java 21 for most services; Payment Service currently targets Java 17.
- Build: Maven, with module-local Maven Wrapper scripts (`mvnw.cmd` on Windows).
- Frameworks/libraries: Spring Boot, Spring MVC/WebFlux, Spring Cloud Config, Eureka, Gateway, OpenFeign, Spring Data JPA/MongoDB, Spring Kafka, Flyway, Jakarta Validation, Thymeleaf, Lombok, and PostgreSQL/MongoDB drivers.
- Versions are currently not uniform across modules: Boot parent versions include 4.1.1, 4.1.2, 4.2.0, and 4.2.1; Spring Cloud BOM versions include 2025.1.3, 2025.1.4, 2026.0.0, and 2026.0.1. Align version families before a production release.
- The repository has a basic Spring Boot context test in each service and unit tests in Order Service; these are not end-to-end or business-flow tests.

## 8. Local development setup

### Prerequisites

- JDK 21 (and a JDK compatible with the Payment Service's Java 17 target).
- Docker Desktop with Docker Compose.
- Ports available: 5432, 5050, 8081, 8761, 8888, 9092, 9098, 1025, 1080, 2181, 27017, 8050, 8060, 8070, 8090, and 8222 as needed.
- A Keycloak realm named `ecommerce` and a client/token configuration matching the gateway's JWT issuer, unless calls are made directly to service ports.

### Start infrastructure

From the repository root:

```powershell
docker compose up -d postgresql mongodb kafka mail-dev keycloak
docker compose ps
```

Useful local UIs:

- MailDev: `http://localhost:1080`
- pgAdmin: `http://localhost:5050`
- Mongo Express: `http://localhost:8081`
- Keycloak: `http://localhost:9098`
- Eureka: `http://localhost:8761`

Start the JVM applications in this order so configuration and discovery are available before dependent services:

1. Config Server
2. Discovery Service
3. Customer, Product, Payment, Order, and Notification Services
4. API Gateway

For example, start a module from the repository root:

```powershell
& ".\services\config-server\mvnw.cmd" -f ".\services\config-server\pom.xml" spring-boot:run
```

Use the corresponding `mvnw.cmd` and `pom.xml` paths for each other service module. Open separate terminals to run services concurrently.

### Database configuration to reconcile before first full run

The current Compose PostgreSQL container initializes its superuser using the local Compose settings. The order, payment, and product application YAML files currently specify a different database username. In addition, the Compose file does not explicitly initialize all three service databases. Ensure the configured database user has permission to create/use `productdb`, `order-db`, and `payment-db`, or update the application settings to match the database you provision.

Do not treat the credential values in local YAML/Compose as secure defaults. Move passwords and signing/client secrets to environment variables or a secret manager before sharing or deploying the project.

### Build and test

Run a module build/test from the repository root, for example:

```powershell
& ".\services\order-service\mvnw.cmd" -f ".\services\order-service\pom.xml" test
```

Repeat for other modules as required. To compile without tests, use `-DskipTests compile`.

## 9. Configuration locations

- Config Server bootstrap: `services/config-server/src/main/resources/application.yml`
- Shared client/Eureka settings: `services/config-server/src/main/resources/configurations/application.yml`
- Service-specific remote configuration: `services/config-server/src/main/resources/configurations/{service-name}.yml`
- Gateway routes: `services/config-server/src/main/resources/configurations/api-gateway-service.yml`
- Local service names and Config Server imports: each service's `src/main/resources/application.yml`
- Infrastructure: repository-root `docker-compose.yml`

Config Server uses the native profile and serves files from the classpath `configurations` directory. Service-specific configuration is selected by the `spring.application.name` in each service.

## 10. Known limitations and verification items

These are visible in the current code/configuration and should be resolved or verified before treating the system as production-ready:

1. **Database account/database mismatch:** Compose initializes PostgreSQL with one username while Product, Order, and Payment configs name another. The service-specific database names also need provisioning. MongoDB root credentials and service settings must likewise stay synchronized.
2. **JWT realm provisioning:** The gateway expects issuer `http://localhost:9098/realms/ecommerce`; Compose starts Keycloak in development mode but does not import or create that realm/client.
3. **Customer existence route spelling:** The current endpoint is `/exits/{customer-id}`, not `/exists/{customer-id}`.
4. **Order/payment consistency:** Order Service compensates failed orders, but the saga state is held in memory. A crash midway leaves a `PENDING` order with its stock deducted, and a payment that completes after the caller timed out is not reversed. Add a durable saga or outbox, and idempotent requests, if required.
5. **Email failure visibility:** Email methods catch `MessagingException` and log a generic warning without preserving the exception details. Payment email is asynchronous, so SMTP errors may appear after the Kafka listener completes.
6. **SMTP development settings:** Confirm MailDev and the notification service agree on SMTP authentication and STARTTLS settings; MailDev commonly runs as an unauthenticated local SMTP sink.
7. **Gateway authentication for service-to-service calls:** Order Service calls Customer, Product, and Payment through the gateway URLs and forwards the caller's bearer token (`BearerTokenRelay`). If that token expires partway through an order, later calls, including the stock release, are rejected. Use client credentials for Order Service if that matters. Direct service ports bypass gateway checks and should be network-restricted.
8. **Security boundary:** Direct service ports are reachable locally. Production deployment should restrict network access and configure a real identity provider/client setup.
9. **Automated coverage:** Apart from the unit tests in Order Service, existing tests are application-context smoke tests. Add focused API, persistence, messaging, and end-to-end tests for critical business behavior.
10. **Payment scope:** Payment Service currently records payment data and emits a notification; it does not perform a real card/PayPal transaction.
11. **Deployment readiness:** Current local Compose configuration uses development images and fixed local ports. Pin image versions and externalize credentials for repeatable deployments.
12. **Product creation:** `POST /api/v1/products` requires an ID, but the entity generates its own. An unused ID returns a 500, and an existing ID (including 501 in the example above, which is in the seed data) overwrites that product.
13. **Order amount and quantities:** Order Service uses the amount sent by the client without checking product prices, and the constraints on items in the product list are not applied because the list elements are not validated.

## 11. Suggested acceptance criteria

For a reliable local demonstration, verify all of the following:

- Config Server returns the expected service configuration and Eureka shows each started service.
- PostgreSQL databases and credentials match application configuration; Flyway completes for Product Service.
- Customer and product CRUD work when called directly and through the authenticated gateway.
- An order with a real customer ID and in-stock product IDs returns an order ID, decrements inventory, and creates an order plus order lines.
- Payment Service records the payment and both Kafka topics receive their corresponding events.
- Notification Service successfully persists notification records and sends both emails to MailDev.
- Invalid customer/product IDs, insufficient stock, invalid request bodies, and downstream outages produce clear errors without silently reporting success.


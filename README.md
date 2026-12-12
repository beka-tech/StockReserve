# StockReserve

**Inventory, order, and fulfillment management backend**

![Java](https://img.shields.io/badge/Java-25-ED8B00?logo=openjdk&logoColor=white)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-6DB33F?logo=springboot&logoColor=white)
![PostgreSQL](https://img.shields.io/badge/PostgreSQL-4169E1?logo=postgresql&logoColor=white)
![Maven](https://img.shields.io/badge/Maven-C71A36?logo=apachemaven&logoColor=white)
![Docker](https://img.shields.io/badge/Docker-2496ED?logo=docker&logoColor=white)
![Status](https://img.shields.io/badge/Status-In%20Development-orange)

StockReserve is a Java backend engineering project designed to coordinate procurement, multi-warehouse inventory, stock reservations, customer orders, payments, and fulfillment within a single modular monolith.

Its central engineering challenge is **allocating limited inventory safely under concurrent requests**, while preserving transactional consistency, traceability, and reliable business state transitions.

> **Project status:** Design and implementation in progress. The capabilities, schema, and API examples below describe the target system, not a claim of completed implementation or verified production performance.

[Technical documentation](Docs.md) · [Architecture](#architecture) · [Getting started](#getting-started) · [Testing](#testing) · [Roadmap](#development-roadmap)

## The problem

When multiple customers compete for the same stock, a naive read-check-write implementation can accept conflicting reservations. Client retries, payment failures, expired reservations, and concurrent fulfillment operations make the problem harder.

StockReserve is designed to answer these questions:

- How do we prevent overselling when requests arrive simultaneously?
- How do we reserve multiple products atomically across warehouses?
- How do we prevent duplicate business effects when clients retry requests?
- How do we coordinate inventory, orders, reservations, and fulfillment without losing consistency?
- How do we apply CQRS and Spring AOP without hiding business logic inside infrastructure?

## Business domains

| Domain            | Target capabilities                                              |
| ----------------- | ---------------------------------------------------------------- |
| Catalog           | Product registration, categories, brands, pricing                |
| Inventory         | Multi-warehouse stock, availability, allocation, movement ledger |
| Procurement       | Suppliers, purchase orders, partial stock receipts               |
| Customer          | Customer profiles and delivery addresses                         |
| Order             | Multi-item orders, lifecycle management, historical prices       |
| Reservation       | Atomic stock allocation, confirmation, cancellation, expiration  |
| Payment           | Simulated authorization, capture, transaction history, refunds   |
| Fulfillment       | Shipment preparation, split shipments, dispatch, tracking        |
| Identity & Access | Authentication, roles, permissions                               |

Two additional platform components provide request idempotency and a transactional outbox for reliable event publication.

## Business workflow

```mermaid
flowchart TD
    A[Register product and supplier] --> B[Approve purchase order]
    B --> C[Receive warehouse stock]
    C --> D[Place customer order]
    D --> E{Reserve all requested items}
    E -->|Insufficient stock| F[Reject and roll back]
    E -->|Success| G[Active reservation]
    G -->|Payment succeeds before deadline| H[Confirm reservation and order]
    G -->|Cancelled or expired| I[Release allocation]
    H --> J[Prepare shipment]
    J --> K[Dispatch and consume allocation]
    K --> L[Deliver shipment and complete order]
```

### Inventory consistency

`available = on_hand - allocated`

| Operation           | On hand | Allocated | Available |
| ------------------- | ------: | --------: | --------: |
| Receive 100 units   |     100 |         0 |       100 |
| Reserve 10 units    |     100 |        10 |        90 |
| Confirm reservation |     100 |        10 |        90 |
| Dispatch 10 units   |      90 |         0 |        90 |

Confirmation converts a temporary reservation into a committed allocation. Physical inventory is deducted only at dispatch. An expired or cancelled active reservation releases its allocation without changing physical stock.

## Architecture

StockReserve uses **Clean Architecture, Domain-Driven Design, CQRS, and Spring AOP** in one deployable application backed by PostgreSQL. Business capabilities are separated inside each Maven module.

```mermaid
flowchart TD
    Client[HTTP client] --> API[REST controllers]
    API --> Pipeline[Spring AOP handler pipeline]
    Pipeline --> Command[Command handlers]
    Pipeline --> Query[Query handlers]
    Command --> Domain[Domain aggregates and invariants]
    Command --> Ports[Application ports]
    Query --> Ports
    Adapters[Infrastructure adapters] -. implement .-> Ports
    Adapters --> DB[(PostgreSQL)]
    Worker[Scheduled workers] --> Pipeline
```

| Layer          | Responsibility                                                                             |
| -------------- | ------------------------------------------------------------------------------------------ |
| Domain         | Aggregates, value objects, business rules and domain events; independent of Spring and JPA |
| Application    | Commands, queries, handlers, ports, DTOs and use-case coordination                         |
| Infrastructure | Persistence adapters, JPA mapping, Flyway, scheduled workers and outbox                    |
| API            | REST controllers, security, exception mapping and application wiring                       |

### CQRS and Spring AOP

Commands express business intentions such as `PlaceOrderCommand` and `DispatchShipmentCommand`. Queries such as `GetStockAvailabilityQuery` return read DTOs without mutating business state. Both sides initially use the same PostgreSQL database.

The planned handler pipeline centralizes logging, validation and execution metrics using Spring AOP, with Spring Security for authorization and Spring transaction management for atomic writes. Business invariants remain explicit in the domain model.

### Reliability design

| Concern                      | Planned approach                                                        |
| ---------------------------- | ----------------------------------------------------------------------- |
| Overselling                  | PostgreSQL row locks, deterministic lock ordering, database constraints |
| Multi-item reservations      | All-or-nothing database transactions                                    |
| Duplicate requests           | Scoped idempotency keys and request fingerprints                        |
| Reservation expiry           | Scheduled worker and deterministic time handling with `Clock`           |
| Concurrent lifecycle changes | Transactional state transitions and locking                             |
| Auditability                 | Immutable stock movements and lifecycle history                         |
| Event delivery               | Transactional outbox with retry-aware publishing                        |
| API errors                   | RFC 9457 Problem Details                                                |

## Database design

The target relational model has **30 application-owned tables**: 28 business tables across nine domains and two platform tables. PostgreSQL schemas organize ownership within one database.

```mermaid
erDiagram
    PRODUCTS ||--o{ STOCK_ITEMS : stocked_as
    WAREHOUSES ||--o{ STOCK_ITEMS : stores
    STOCK_ITEMS ||--o{ STOCK_MOVEMENTS : records
    SUPPLIERS ||--o{ PURCHASE_ORDERS : supplies
    CUSTOMERS ||--o{ ORDERS : places
    ORDERS ||--|{ ORDER_LINES : contains
    PRODUCTS ||--o{ ORDER_LINES : ordered_as
    ORDERS ||--o| RESERVATIONS : requires
    RESERVATIONS ||--|{ RESERVATION_LINES : contains
    ORDER_LINES ||--o{ RESERVATION_LINES : allocated_by
    STOCK_ITEMS ||--o{ RESERVATION_LINES : allocates
    ORDERS ||--o{ PAYMENTS : paid_by
    ORDERS ||--o{ SHIPMENTS : fulfilled_by
    SHIPMENTS ||--|{ SHIPMENT_LINES : contains
    RESERVATION_LINES ||--o{ SHIPMENT_LINES : consumed_by
```

This is a simplified view of the core relationships. See [Docs.md — Relational data model and ERD](Docs.md#7-relational-data-model-and-erd) for all 30 tables, columns, foreign keys, cardinalities, aggregate boundaries and constraints.

## Technology stack

| Technology                  | Purpose                                                  |
| --------------------------- | -------------------------------------------------------- |
| Java 25                     | Core language and domain modelling                       |
| Spring Boot                 | Application runtime and REST API                         |
| Spring AOP                  | Handler-level cross-cutting concerns                     |
| Spring Security             | Authentication and authorization                         |
| Spring Data JPA / Hibernate | Persistence and query projections                        |
| PostgreSQL                  | Relational storage, transactions and concurrency control |
| Flyway                      | Versioned database migrations                            |
| Maven                       | Multi-module build and dependency management             |
| Docker Compose              | Local database infrastructure                            |
| JUnit 5 / Testcontainers    | Unit and PostgreSQL integration testing                  |
| OpenAPI                     | API documentation                                        |
| Actuator / Micrometer       | Health, metrics and observability                        |

## Repository structure

Target layout:

```text
stockreserve/
├── stockreserve-api/             # REST, security, application wiring
├── stockreserve-application/     # CQRS handlers, ports, DTOs
├── stockreserve-domain/          # Business models and invariants
├── stockreserve-infrastructure/  # Persistence, migrations, workers
├── docker-compose.yml
├── pom.xml
├── README.md
└── Docs.md
```

## Getting started

These commands assume the planned Maven modules, Compose service and Spring configuration are present in your checkout. Adjust them to match the current repository.

### Prerequisites

- JDK 25
- Maven 3.9+ (or the repository's Maven wrapper, if provided)
- Docker Desktop or Docker Engine with Compose v2

### Start PostgreSQL

From the repository root:

```bash
docker compose up -d --wait
docker compose ps
```

Configure the application using the database credentials defined in your Compose configuration. The intended environment variables are `DB_URL`, `DB_USERNAME`, `DB_PASSWORD`, and `SERVER_PORT`; do not commit credentials. Use the actual configuration keys in your checkout if they differ.

| Setting                    | Intended local value                             |
| -------------------------- | ------------------------------------------------ |
| Database                   | `stockreserve`                                   |
| Host JDBC URL              | `jdbc:postgresql://localhost:54332/stockreserve` |
| API port                   | `8081`                                           |
| Database schema management | Flyway; Hibernate `ddl-auto=validate`            |

The ports above reflect the project's earlier local configuration. Verify the published database port and API settings before connecting.

### Build and run

```bash
mvn clean verify
mvn clean package
```

Launch the API module from your IDE, or, once the executable Spring Boot JAR is configured, run the generated artifact:

```bash
# Replace the placeholder with the actual built JAR filename.
java -jar stockreserve-api/target/<actual-api-jar>.jar
```

Planned local development URLs (when configured and enabled):

| Resource        | URL                                     |
| --------------- | --------------------------------------- |
| API             | `http://localhost:8081/api/v1`          |
| Swagger UI      | `http://localhost:8081/swagger-ui.html` |
| Health endpoint | `http://localhost:8081/actuator/health` |

## API overview

Selected target endpoints; refer to the implemented OpenAPI specification as features become available.

| Method | Endpoint                                 | Purpose                       |
| ------ | ---------------------------------------- | ----------------------------- |
| POST   | `/api/v1/products`                       | Register product              |
| POST   | `/api/v1/warehouses`                     | Register warehouse            |
| POST   | `/api/v1/purchase-orders`                | Create purchase order         |
| POST   | `/api/v1/purchase-orders/{id}/receipts`  | Receive stock                 |
| GET    | `/api/v1/inventory/availability?sku=...` | Read availability             |
| POST   | `/api/v1/orders`                         | Place order and reserve stock |
| GET    | `/api/v1/orders/{id}`                    | Read order                    |
| POST   | `/api/v1/orders/{id}/cancel`             | Cancel eligible order         |
| POST   | `/api/v1/orders/{id}/payments`           | Initiate simulated payment    |
| POST   | `/api/v1/orders/{id}/shipments`          | Prepare shipment              |
| POST   | `/api/v1/shipments/{id}/dispatch`        | Dispatch stock                |
| GET    | `/api/v1/shipments/{id}/tracking`        | Read shipment tracking        |

## Testing

The test strategy prioritizes correctness rather than endpoint count:

- **Unit tests:** domain invariants, quantity arithmetic, state machines, expiration boundaries.
- **Integration tests:** real PostgreSQL migrations, repository behavior, constraints and transaction rollback using Testcontainers.
- **Spring tests:** handler proxying, validation, advice ordering, and error mapping.
- **Concurrency tests:** overselling prevention, duplicate requests, competing reservation transitions, atomic multi-item allocation.
- **End-to-end tests:** procure stock, place order, reserve, simulate payment, dispatch and deliver.

### Target concurrency acceptance test

| Metric                       | Expected result |
| ---------------------------- | --------------: |
| Initial available units      |             100 |
| Concurrent one-unit requests |           1,000 |
| Committed allocations        |             100 |
| Insufficient-stock outcomes  |             900 |
| Oversold units               |               0 |

These are acceptance criteria, **not measured benchmark results**. Requests use unique idempotency keys, reservations do not expire during the test, and infrastructure failures are excluded from the expected counts.

## Development roadmap

The initial seven-day milestone focuses on a single working vertical workflow, rather than completing every capability in all nine domains.

- [ ] Day 1 — Model the nine domains, define invariants, establish the relational schema and module boundaries.
- [ ] Day 2 — Implement catalog, procurement and inventory commands.
- [ ] Day 3 — Implement customer, order and reservation workflows with CQRS.
- [ ] Day 4 — Build the shared Spring AOP pipeline and read-side queries.
- [ ] Day 5 — Connect simulated payments, fulfillment and stock dispatch.
- [ ] Day 6 — Add locking, idempotency, expiration and basic access controls.
- [ ] Day 7 — Verify the end-to-end workflow, concurrency behavior and rollback; document results.

Subsequent milestones expand business coverage, recovery, security, observability and deployment readiness. Live payments, external message brokers, microservices, returns management and automatic warehouse routing are outside the initial scope.

## Documentation

The [catalog domain guide](docs/catalog-domain.md) walks through registering a product, changing its price, and reading the resulting events.

[**Docs.md — System design and engineering documentation**](Docs.md) is the detailed design reference for:

- Complete database ERD and Flyway migration order
- Domain aggregates, value objects, invariants and lifecycle rules
- CQRS handlers, Spring AOP pipeline and module boundaries
- Transaction management, concurrency, idempotency and outbox design
- API contracts, security, observability and acceptance criteria
- Architecture decisions and known limitations

## Engineering focus

StockReserve is a hands-on exploration of backend system design where **correctness under contention, explicit domain rules, and reliable state changes** matter more than the number of endpoints or frameworks used.

# StockReserve — System Design & Engineering Documentation

> **Project:** StockReserve Enterprise — Inventory, Order & Fulfillment Management System  
> **Architecture:** Modular monolith · Clean Architecture · CQRS · Spring AOP  
> **Stack:** Java 25 · Spring Boot · PostgreSQL · Flyway · Maven · Docker Compose  
> **Status:** Proposed design and implementation roadmap (not an implemented or verified system)  
> **Scope:** Nine business domains, 28 business tables, two platform tables, one application and one database.

## Table of contents

- [1. Project overview](#1-project-overview)
- [2. Scope and design decisions](#2-scope-and-design-decisions)
- [3. Business domains and ubiquitous language](#3-business-domains-and-ubiquitous-language)
- [4. Business workflows](#4-business-workflows)
- [5. Architecture and module boundaries](#5-architecture-and-module-boundaries)
- [6. Domain models and aggregates](#6-domain-models-and-aggregates)
- [7. Relational data model and ERD](#7-relational-data-model-and-erd)
- [8. Domain invariants and state machines](#8-domain-invariants-and-state-machines)
- [9. CQRS design](#9-cqrs-design)
- [10. Spring AOP and cross-cutting concerns](#10-spring-aop-and-cross-cutting-concerns)
- [11. Transactions, concurrency and reliability](#11-transactions-concurrency-and-reliability)
- [12. Domain events and transactional outbox](#12-domain-events-and-transactional-outbox)
- [13. API contracts](#13-api-contracts)
- [14. Security and observability](#14-security-and-observability)
- [15. Database migrations and local development](#15-database-migrations-and-local-development)
- [16. Testing and acceptance criteria](#16-testing-and-acceptance-criteria)
- [17. Seven-day implementation plan](#17-seven-day-implementation-plan)
- [18. Architecture decisions and limitations](#18-architecture-decisions-and-limitations)

## 1. Project overview

StockReserve is a backend system that coordinates the acquisition, storage, allocation, sale and shipment of physical products. Its central engineering problem is **allocating scarce inventory correctly while multiple requests compete for the same stock**.

A distributor receives products from suppliers into several warehouses. Customers submit orders, the system reserves inventory, payments confirm commercial commitments, and fulfillment dispatches goods. The system must remain consistent when clients retry requests, transactions fail, reservations expire, or workers execute concurrently.

### Objectives

- Protect inventory from overselling and invalid adjustments.
- Support multi-product orders, multiple warehouses and split shipments.
- Maintain traceable procurement, stock movement, reservation, order and payment histories.
- Separate write-side business decisions from read-side information retrieval using CQRS.
- Apply Spring AOP to reusable handler-level logging, validation and performance measurement.
- Practise explicit domain invariants, database constraints, transaction boundaries, concurrency control and idempotency.
- Demonstrate correctness through executable tests rather than endpoint count alone.

### Engineering success criteria

The first working release must demonstrate an end-to-end path from product registration and stock receipt to reservation, simulated payment and shipment dispatch. A controlled concurrency test must show that 1,000 one-unit requests for 100 available units produce 100 committed allocations, 900 insufficient-stock outcomes and no overselling (excluding infrastructure failures, with no expiration during the test).

## 2. Scope and design decisions

| Included in the design                                    | Deliberately deferred or simplified                                      |
| --------------------------------------------------------- | ------------------------------------------------------------------------ |
| Nine business domains and 30 relational tables            | Independent microservices and distributed databases                      |
| Multiple warehouses; one SKU per product                  | Product variants, lot/serial tracking and warehouse optimization         |
| Multi-item orders and all-or-nothing reservation creation | Backorders, partial reservation creation and automatic warehouse routing |
| One reservation per order; split shipments                | Re-reservation of expired orders; create a new order instead             |
| Partial procurement receipts and shipment quantities      | Full receiving-document, returns and reverse-logistics domains           |
| Simulated payment authorization, capture and refund       | Live payment provider, tax engine and full accounting ledger             |
| Basic role-based authorization                            | Production identity federation and complete account recovery             |
| PostgreSQL transactional outbox design                    | External broker and guaranteed external integration in week one          |

The commercial and physical inventory events are intentionally separated: **confirmation keeps stock allocated; dispatch consumes it.** A confirmed reservation does not expire merely because its original payment deadline passes.

All schemas and business modules share one database transaction manager. Schema separation expresses ownership, not an independent deployment or security boundary. No actual schema migration, endpoint or performance result is claimed in this document.

## 3. Business domains and ubiquitous language

| Domain                       | Responsibility                                        | Owns                                             |
| ---------------------------- | ----------------------------------------------------- | ------------------------------------------------ |
| Catalog                      | Define sellable products and prices                   | Product, Category, Brand                         |
| Inventory                    | Control physical resources and allocation counters    | Warehouse, StockItem, StockMovement              |
| Procurement                  | Purchase and receive goods from suppliers             | Supplier, PurchaseOrder, PurchaseOrderLine       |
| Customer                     | Maintain customer profiles and addresses              | Customer, Address                                |
| Order (Sales)                | Manage purchasing intentions and commercial lifecycle | Order, OrderLine, OrderHistory                   |
| Reservation                  | Manage temporary and confirmed claims on stock        | Reservation, ReservationLine, ReservationHistory |
| Payment                      | Track authorization, capture and refund outcomes      | Payment, PaymentTransaction, Refund              |
| Fulfillment                  | Manage physical dispatch and delivery                 | Shipment, ShipmentLine, ShipmentTracking         |
| Identity & Access            | Manage authentication and authorization               | User, Role, Permission, UserRole, RolePermission |
| Platform (technical support) | Deduplicate requests and publish durable events       | IdempotencyRecord, OutboxEvent                   |

Platform is supporting infrastructure, not a tenth business domain.

| Term           | Definition                                                                         |
| -------------- | ---------------------------------------------------------------------------------- |
| SKU            | Stable unique product code                                                         |
| On-hand        | Physical units held in a warehouse                                                 |
| Allocated      | Units held for active or confirmed reservations and not yet dispatched or released |
| Available      | On-hand minus allocated                                                            |
| Reservation    | Time-limited allocation before confirmation                                        |
| Confirmation   | Converts a temporary reservation into a committed allocation                       |
| Dispatch       | Physical stock leaves a warehouse; both on-hand and allocated decrease             |
| Stock movement | Immutable record of inventory quantity deltas and their cause                      |
| Idempotency    | Repeating the same operation identity cannot repeat its business effect            |
| Aggregate      | Domain consistency boundary controlled by an aggregate root                        |

## 4. Business workflows

### 4.1 Procure-to-stock

```mermaid
flowchart LR
    A[Register supplier and product] --> B[Create purchase order]
    B --> C[Approve purchase order]
    C --> D[Receive goods]
    D --> E[Increase warehouse stock]
    E --> F[Append stock movement]
```

Receiving increments both the purchase order line's received quantity and the stock item's on-hand quantity in the same transaction. Receipt quantities must not exceed outstanding quantities. Each receipt command has an operation identity to prevent duplicate effects.

### 4.2 Order-to-fulfillment

```mermaid
sequenceDiagram
    actor Client
    participant Order as Sales application
    participant Reservation
    participant Inventory
    participant Payment
    participant Fulfillment
    Client->>Order: Place order
    Order->>Reservation: Create reservation
    Reservation->>Inventory: Allocate all requested lines
    Note over Order,Inventory: One local transaction: order, reservation, stock, movement
    Order-->>Client: Order reserved
    Client->>Payment: Request payment
    Payment-->>Order: Capture outcome
    Order->>Reservation: Confirm before deadline
    Note over Order,Reservation: Record outcome and confirm atomically when eligible
    Order->>Fulfillment: Prepare shipment
    Fulfillment->>Inventory: Dispatch allocated units
    Note over Fulfillment,Inventory: One local transaction: shipment and stock deltas
    Fulfillment-->>Order: Delivery recorded
    Order-->>Client: Completed after all quantities delivered
```

If any allocation fails, roll back the entire order-placement transaction. Payment is a separate use case, not an external network call inside the allocation transaction. A captured payment that arrives after expiration or cancellation must be recorded and reconciled/refunded, not used to resurrect the reservation.

### 4.3 Stock quantity effects

| Operation (10 units)                      | On-hand delta | Allocated delta | Available delta |
| ----------------------------------------- | ------------: | --------------: | --------------: |
| Receive                                   |           +10 |               0 |             +10 |
| Reserve                                   |             0 |             +10 |             -10 |
| Confirm                                   |             0 |               0 |               0 |
| Cancel or expire an unconsumed allocation |             0 |             -10 |             +10 |
| Dispatch confirmed stock                  |           -10 |             -10 |               0 |
| Adjust physical stock                     |         +/-10 |               0 |           +/-10 |

Example: receive 100, reserve 10, confirm 10, dispatch 10. On-hand becomes 90; allocated becomes 0; available remains 90 from reservation onward.

## 5. Architecture and module boundaries

```mermaid
flowchart TD
    Client[HTTP clients] --> API[stockreserve-api]
    API --> Proxy[Spring proxy / handler pipeline]
    Proxy --> App[stockreserve-application]
    App --> Domain[stockreserve-domain]
    App --> Ports[Application ports]
    Infra[stockreserve-infrastructure] -. implements .-> Ports
    Infra --> Domain
    API -. composition root .-> Infra
    Infra --> DB[(PostgreSQL)]
    Worker[Scheduled workers] --> Proxy
```

### Maven modules

```text
stockreserve/
├── pom.xml                         # Parent / dependency management
├── stockreserve-domain/
├── stockreserve-application/
├── stockreserve-infrastructure/
├── stockreserve-api/
├── docker-compose.yml
├── README.md
└── Docs.md
```

| Module         | Responsibilities                                                  | Compile-time dependencies (project modules) |
| -------------- | ----------------------------------------------------------------- | ------------------------------------------- |
| Domain         | Entities, value objects, invariants, domain events, exceptions    | None                                        |
| Application    | Use cases, commands, queries, DTOs, ports and typed results       | Domain                                      |
| Infrastructure | JPA entities and mappers, adapters, migrations, scheduler, outbox | Application, Domain                         |
| API            | REST controllers, security, exception mapping, Spring wiring      | Application, Infrastructure                 |

Within each module organize code by capability: `catalog`, `inventory`, `procurement`, `customer`, `order`, `reservation`, `payment`, `fulfillment`, `identity`. Keep `shared` or `common` small.

```text
stockreserve-application/src/main/java/et/stockreserve/application/
├── common/
│   ├── command/       # CommandHandler<C, R>
│   ├── query/         # QueryHandler<Q, R>
│   └── result/        # Result<V, E>
├── inventory/
│   ├── command/
│   ├── query/
│   └── port/
└── reservation/
    ├── command/
    ├── query/
    └── port/
```

Place Spring-specific aspects and advisor configuration in infrastructure/API, rather than in the pure domain. Application use cases may use Spring `@Transactional` as a pragmatic dependency; strict framework isolation would instead use a transaction port or outer decorator. Do not let the domain import JPA, Spring MVC, application commands or persistence adapters.

### Ownership rules

- Use identifiers and contracts to cross domain boundaries; avoid cross-domain JPA entity graphs and direct writes to another module's tables.
- Coordinate critical multi-domain work explicitly in application handlers or orchestration services.
- Repositories persist aggregate state; query ports return read DTOs and may join tables across domains for reporting.
- Database foreign keys preserve referential integrity within the modular monolith, but do not enforce Java module boundaries. Add architecture tests as the project grows.

## 6. Domain models and aggregates

| Domain      | Proposed aggregate roots | Child entities / records                |
| ----------- | ------------------------ | --------------------------------------- |
| Catalog     | Product, Category, Brand | —                                       |
| Inventory   | Warehouse, StockItem     | StockMovement (append-only ledger)      |
| Procurement | Supplier, PurchaseOrder  | PurchaseOrderLine                       |
| Customer    | Customer                 | Address                                 |
| Order       | Order                    | OrderLine, OrderHistory                 |
| Reservation | Reservation              | ReservationLine, ReservationHistory     |
| Payment     | Payment                  | PaymentTransaction, Refund              |
| Fulfillment | Shipment                 | ShipmentLine, ShipmentTracking          |
| Identity    | User, Role, Permission   | UserRole, RolePermission (associations) |

There are 15 proposed aggregate roots. History and ledger records can be appended through dedicated persistence ports without loading an aggregate's entire history into memory. The two platform tables are not business aggregates.

### Representative domain behavior

| Aggregate     | Business operations                                             |
| ------------- | --------------------------------------------------------------- |
| Product       | register, changePrice, deactivate                               |
| StockItem     | receive, allocate, release, consume, adjust                     |
| PurchaseOrder | addLine, submit, approve, receive, cancel                       |
| Customer      | register, addAddress, changeDefaultAddress                      |
| Order         | place, markReserved, markPaid, markDispatched, complete, cancel |
| Reservation   | create, confirm(now), expire(now), cancel, recordFulfillment    |
| Payment       | authorize, capture, recordFailure, requestRefund, recordRefund  |
| Shipment      | prepare, dispatch, markInTransit, deliver                       |
| User / Role   | assignRole, revokeRole / grantPermission, revokePermission      |

### Value objects

`Sku`, `Quantity`, `Money`, `StockLevel`, `ReservationPeriod`, `Email`, `PhoneNumber`, `OrderNumber`, `PurchaseOrderNumber`, `TrackingNumber`, `PermissionCode` and strongly typed IDs (`ProductId`, `WarehouseId`, `StockItemId`, `OrderId`, etc.). These usually map to columns, not independent tables.

Use `BigDecimal` for money, explicit currency codes, `Instant` for timestamps, immutable identities, and guarded domain operations instead of unrestricted setters. Inject a `Clock` at application boundaries for deterministic expiration tests.

## 7. Relational data model and ERD

### 7.1 Complete table inventory

| PostgreSQL schema | Tables                                                  |  Count |
| ----------------- | ------------------------------------------------------- | -----: |
| `catalog`         | categories, brands, products                            |      3 |
| `inventory`       | warehouses, stock_items, stock_movements                |      3 |
| `procurement`     | suppliers, purchase_orders, purchase_order_lines        |      3 |
| `customer`        | customers, addresses                                    |      2 |
| `sales`           | orders, order_lines, order_history                      |      3 |
| `reservation`     | reservations, reservation_lines, reservation_history    |      3 |
| `payment`         | payments, payment_transactions, refunds                 |      3 |
| `fulfillment`     | shipments, shipment_lines, shipment_tracking            |      3 |
| `identity`        | users, roles, permissions, user_roles, role_permissions |      5 |
| `platform`        | idempotency_records, outbox_events                      |      2 |
| **Total**         | **28 business + 2 platform tables**                     | **30** |

### 7.2 Master ERD — all 30 tables

The diagrams use unqualified table names for readability; the preceding table specifies their PostgreSQL schemas. `PK` = primary key, `FK` = foreign key, `UK` = unique key. Mermaid diagrams render on GitHub. Parent-to-child minimum cardinalities describe legal domain states; SQL foreign keys alone do not enforce nonempty child collections.

```mermaid
erDiagram
    CATEGORIES ||--o{ PRODUCTS : classifies
    BRANDS o|--o{ PRODUCTS : brands
    PRODUCTS ||--o{ STOCK_ITEMS : stocked_as
    WAREHOUSES ||--o{ STOCK_ITEMS : stores
    STOCK_ITEMS ||--o{ STOCK_MOVEMENTS : records
    SUPPLIERS ||--o{ PURCHASE_ORDERS : supplies
    WAREHOUSES ||--o{ PURCHASE_ORDERS : destination
    PURCHASE_ORDERS ||--o{ PURCHASE_ORDER_LINES : contains
    PRODUCTS ||--o{ PURCHASE_ORDER_LINES : purchased_as
    PURCHASE_ORDER_LINES o|--o{ STOCK_MOVEMENTS : receipt_source
    CUSTOMERS ||--o{ ADDRESSES : owns
    CUSTOMERS ||--o{ ORDERS : places
    ADDRESSES ||--o{ ORDERS : ships_to
    ORDERS ||--|{ ORDER_LINES : contains
    ORDERS ||--o{ ORDER_HISTORY : records
    PRODUCTS ||--o{ ORDER_LINES : ordered_as
    ORDERS ||--o| RESERVATIONS : reserves
    RESERVATIONS ||--|{ RESERVATION_LINES : contains
    RESERVATIONS ||--o{ RESERVATION_HISTORY : records
    STOCK_ITEMS ||--o{ RESERVATION_LINES : allocates
    ORDER_LINES ||--o{ RESERVATION_LINES : allocated_as
    RESERVATION_LINES o|--o{ STOCK_MOVEMENTS : allocation_source
    ORDERS ||--o{ PAYMENTS : paid_by
    PAYMENTS ||--o{ PAYMENT_TRANSACTIONS : records
    PAYMENTS ||--o{ REFUNDS : refunds
    ORDERS ||--o{ SHIPMENTS : fulfilled_by
    WAREHOUSES ||--o{ SHIPMENTS : dispatches
    SHIPMENTS ||--|{ SHIPMENT_LINES : contains
    ORDER_LINES ||--o{ SHIPMENT_LINES : ships_as
    RESERVATION_LINES ||--o{ SHIPMENT_LINES : fulfills
    SHIPMENTS ||--o{ SHIPMENT_TRACKING : tracks
    SHIPMENT_LINES o|--o{ STOCK_MOVEMENTS : dispatch_source
    USERS o|--o| CUSTOMERS : authenticates
    USERS ||--o{ USER_ROLES : assigned
    ROLES ||--o{ USER_ROLES : membership
    ROLES ||--o{ ROLE_PERMISSIONS : grants
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : membership
    IDEMPOTENCY_RECORDS {
        uuid id PK
        string scope
        string idempotency_key
    }
    OUTBOX_EVENTS {
        uuid id PK
        uuid aggregate_id
        string event_type
    }
```

### 7.3 Catalog, Inventory and Procurement — detailed ERD

```mermaid
erDiagram
    CATEGORIES ||--o{ PRODUCTS : classifies
    BRANDS o|--o{ PRODUCTS : brands
    PRODUCTS ||--o{ STOCK_ITEMS : stocked_as
    WAREHOUSES ||--o{ STOCK_ITEMS : stores
    STOCK_ITEMS ||--o{ STOCK_MOVEMENTS : records
    SUPPLIERS ||--o{ PURCHASE_ORDERS : supplies
    WAREHOUSES ||--o{ PURCHASE_ORDERS : destination
    PURCHASE_ORDERS ||--o{ PURCHASE_ORDER_LINES : contains
    PRODUCTS ||--o{ PURCHASE_ORDER_LINES : purchased_as
    PURCHASE_ORDER_LINES o|--o{ STOCK_MOVEMENTS : receipt_source
    CATEGORIES {
        uuid id PK
        varchar name
        text description
        boolean active
    }
    BRANDS {
        uuid id PK
        varchar name
        text description
        boolean active
    }
    PRODUCTS {
        uuid id PK
        uuid category_id FK
        uuid brand_id FK "nullable"
        varchar sku UK
        varchar name
        text description
        numeric selling_price
        varchar currency
        boolean active
        timestamptz created_at
    }
    WAREHOUSES {
        uuid id PK
        varchar code UK
        varchar name
        varchar location
        boolean active
    }
    STOCK_ITEMS {
        uuid id PK
        uuid product_id FK
        uuid warehouse_id FK
        int on_hand
        int allocated
        int reorder_level
        bigint version
        timestamptz updated_at
    }
    STOCK_MOVEMENTS {
        uuid id PK
        uuid stock_item_id FK
        uuid purchase_order_line_id FK "nullable"
        uuid reservation_line_id FK "nullable"
        uuid shipment_line_id FK "nullable"
        varchar movement_type
        int on_hand_delta
        int allocated_delta
        text reason
        timestamptz created_at
    }
    SUPPLIERS {
        uuid id PK
        varchar code UK
        varchar name
        varchar email
        varchar phone
        text address
        boolean active
    }
    PURCHASE_ORDERS {
        uuid id PK
        uuid supplier_id FK
        uuid warehouse_id FK
        varchar po_number UK
        varchar status
        numeric total_amount
        varchar currency
        bigint version
        timestamptz created_at
        timestamptz expected_at
    }
    PURCHASE_ORDER_LINES {
        uuid id PK
        uuid purchase_order_id FK
        uuid product_id FK
        int ordered_quantity
        int received_quantity
        numeric unit_cost
    }
```

`stock_items` resolves the product/warehouse many-to-many association; enforce `UNIQUE(product_id, warehouse_id)`. `stock_movements` is an append-only ledger with signed deltas. Its optional source foreign keys point to receipt, allocation/release or dispatch records, depending on movement type. Manual adjustments carry an explicit reason. In a dispatch movement, use the shipment line as the source and derive its reservation line through that relationship.

### 7.4 Customer, Sales, Reservation, Payment and Fulfillment — detailed ERD

```mermaid
erDiagram
    CUSTOMERS ||--o{ ADDRESSES : owns
    CUSTOMERS ||--o{ ORDERS : places
    ADDRESSES ||--o{ ORDERS : ships_to
    ORDERS ||--|{ ORDER_LINES : contains
    ORDERS ||--o{ ORDER_HISTORY : records
    PRODUCTS ||--o{ ORDER_LINES : ordered_as
    ORDERS ||--o| RESERVATIONS : reserves
    RESERVATIONS ||--|{ RESERVATION_LINES : contains
    RESERVATIONS ||--o{ RESERVATION_HISTORY : records
    STOCK_ITEMS ||--o{ RESERVATION_LINES : allocates
    ORDER_LINES ||--o{ RESERVATION_LINES : allocated_as
    ORDERS ||--o{ PAYMENTS : paid_by
    PAYMENTS ||--o{ PAYMENT_TRANSACTIONS : records
    PAYMENTS ||--o{ REFUNDS : refunds
    ORDERS ||--o{ SHIPMENTS : fulfilled_by
    WAREHOUSES ||--o{ SHIPMENTS : dispatches
    SHIPMENTS ||--|{ SHIPMENT_LINES : contains
    ORDER_LINES ||--o{ SHIPMENT_LINES : ships_as
    RESERVATION_LINES ||--o{ SHIPMENT_LINES : fulfills
    SHIPMENTS ||--o{ SHIPMENT_TRACKING : tracks
    CUSTOMERS {
        uuid id PK
        uuid user_id FK,UK "nullable"
        varchar first_name
        varchar last_name
        varchar email UK
        varchar phone
        boolean active
        timestamptz created_at
    }
    ADDRESSES {
        uuid id PK
        uuid customer_id FK
        varchar country
        varchar city
        varchar region
        varchar street
        varchar postal_code
        boolean is_default
    }
    ORDERS {
        uuid id PK
        uuid customer_id FK
        uuid shipping_address_id FK
        varchar order_number UK
        varchar status
        numeric total_amount
        varchar currency
        jsonb address_snapshot
        bigint version
        timestamptz created_at
    }
    ORDER_LINES {
        uuid id PK
        uuid order_id FK
        uuid product_id FK
        int quantity
        numeric unit_price
    }
    ORDER_HISTORY {
        uuid id PK
        uuid order_id FK
        varchar previous_status
        varchar new_status
        text reason
        timestamptz occurred_at
    }
    RESERVATIONS {
        uuid id PK
        uuid order_id FK,UK
        varchar status
        timestamptz created_at
        timestamptz expires_at
        timestamptz confirmed_at "nullable"
        bigint version
    }
    RESERVATION_LINES {
        uuid id PK
        uuid reservation_id FK
        uuid order_line_id FK
        uuid stock_item_id FK
        int quantity
    }
    RESERVATION_HISTORY {
        uuid id PK
        uuid reservation_id FK
        varchar previous_status
        varchar new_status
        timestamptz occurred_at
    }
    PAYMENTS {
        uuid id PK
        uuid order_id FK
        numeric amount
        varchar currency
        varchar method
        varchar status
        varchar provider
        bigint version
        timestamptz created_at
    }
    PAYMENT_TRANSACTIONS {
        uuid id PK
        uuid payment_id FK
        varchar provider_reference "nullable until known"
        varchar transaction_type
        numeric amount
        varchar status
        timestamptz created_at
    }
    REFUNDS {
        uuid id PK
        uuid payment_id FK
        numeric amount
        varchar status
        text reason
        timestamptz created_at
    }
    SHIPMENTS {
        uuid id PK
        uuid order_id FK
        uuid warehouse_id FK
        varchar tracking_number UK "nullable before assignment"
        varchar carrier
        varchar status
        bigint version
        timestamptz dispatched_at "nullable"
        timestamptz delivered_at "nullable"
    }
    SHIPMENT_LINES {
        uuid id PK
        uuid shipment_id FK
        uuid order_line_id FK
        uuid reservation_line_id FK
        int quantity
    }
    SHIPMENT_TRACKING {
        uuid id PK
        uuid shipment_id FK
        varchar status
        varchar location
        text description
        timestamptz occurred_at
    }
```

The `PRODUCTS`, `STOCK_ITEMS` and `WAREHOUSES` nodes are references to existing tables, not new tables. An order line captures what was purchased and the price at that moment. A reservation line captures where it was allocated. A shipment line captures what is planned for dispatch and becomes a physical shipment fact only when dispatched. A single order line can have several reservation lines and shipments.

### 7.5 Identity and platform — detailed ERD

```mermaid
erDiagram
    USERS ||--o{ USER_ROLES : assigned
    ROLES ||--o{ USER_ROLES : membership
    ROLES ||--o{ ROLE_PERMISSIONS : grants
    PERMISSIONS ||--o{ ROLE_PERMISSIONS : membership
    USERS o|--o| CUSTOMERS : authenticates
    USERS {
        uuid id PK
        varchar username UK
        varchar email UK
        varchar password_hash
        boolean enabled
        timestamptz created_at
    }
    ROLES {
        uuid id PK
        varchar name UK
        text description
    }
    PERMISSIONS {
        uuid id PK
        varchar code UK
        text description
    }
    USER_ROLES {
        uuid user_id PK,FK
        uuid role_id PK,FK
        timestamptz assigned_at
    }
    ROLE_PERMISSIONS {
        uuid role_id PK,FK
        uuid permission_id PK,FK
    }
    IDEMPOTENCY_RECORDS {
        uuid id PK
        varchar scope
        varchar idempotency_key
        varchar request_hash
        varchar status
        int response_status
        jsonb response_body
        timestamptz created_at
        timestamptz expires_at
    }
    OUTBOX_EVENTS {
        uuid id PK
        varchar aggregate_type
        uuid aggregate_id
        varchar event_type
        jsonb payload
        varchar status
        int retry_count
        timestamptz created_at
        timestamptz published_at
    }
```

The platform tables deliberately do not contain foreign keys to arbitrary aggregates. The user/role and role/permission associations have composite primary keys. An optional unique `customers.user_id` allows guest customer records and staff accounts without customer profiles.

### 7.6 Physical schema conventions and key constraints

| Concern          | Proposed convention                                                                                                          |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| Identity         | UUID primary keys generated by the application; composite keys for association tables                                        |
| Money            | `NUMERIC(19,4)` and three-letter currency code; validate currency and rounding policy                                        |
| Time             | `TIMESTAMPTZ`, UTC instants, injected clock in application                                                                   |
| Quantities       | `INTEGER`; nonnegative counters and positive line quantities                                                                 |
| Concurrency      | `BIGINT NOT NULL DEFAULT 0` for versioned mutable aggregates                                                                 |
| Status           | `VARCHAR` plus `CHECK` of allowed enum values                                                                                |
| Required columns | `NOT NULL` by default for IDs, quantities, required statuses and business keys; nullable optional fields explicitly declared |
| History          | Append-only movements, transition histories and transaction outcomes; restrict destructive deletes                           |
| Foreign keys     | Schema-qualified references; prefer restrictive deletion for historical business data                                        |

Critical constraints and indexes:

| Table                | Constraint / index                                                                               |
| -------------------- | ------------------------------------------------------------------------------------------------ |
| products             | Unique SKU; selling price >= 0                                                                   |
| stock_items          | Unique `(product_id, warehouse_id)`; `0 <= allocated <= on_hand`; reorder level >= 0             |
| purchase_order_lines | `ordered_quantity > 0`; `0 <= received_quantity <= ordered_quantity`; unit cost >= 0             |
| order_lines          | Quantity > 0; unit price >= 0                                                                    |
| orders               | Unique order number; total >= 0; composite FK or transactional verification of address ownership |
| addresses            | Unique partial index on customer ID where `is_default = true`                                    |
| reservations         | Unique order ID; `expires_at > created_at`; partial index on `(expires_at, id)` for ACTIVE rows  |
| reservation_lines    | Quantity > 0; unique `(reservation_id, order_line_id, stock_item_id)`                            |
| payments / refunds   | Positive operation amounts; currency consistency and cumulative caps enforced transactionally    |
| shipment_lines       | Quantity > 0; unique `(shipment_id, reservation_line_id)`                                        |
| idempotency_records  | Unique `(scope, idempotency_key)`; expiration index                                              |
| outbox_events        | Pending-event index on `(created_at, id)`; nonnegative retry count                               |

Index frequently joined referencing foreign keys (PostgreSQL does not automatically index the referencing side). Add indexes for actual query filters and ordering, e.g. `(customer_id, created_at, id)` on orders. Cross-row totals, state transitions and relationships involving multiple parents require explicit transactional enforcement or stronger composite constraints; simple `CHECK` constraints cannot enforce those by themselves.

## 8. Domain invariants and state machines

### 8.1 Inventory and allocation invariants

For every stock item:

```text
onHand >= 0
allocated >= 0
allocated <= onHand
available = onHand - allocated
allocated = sum of outstanding quantities for ACTIVE or CONFIRMED reservations
```

Outstanding quantity is the reserved quantity minus dispatched quantity (and any explicitly released quantity, if supported). In this initial policy, cancellation releases all unconsumed units and is prohibited after any dispatch. Partial dispatch remains CONFIRMED until all lines are dispatched; then the reservation becomes FULFILLED. Do not count draft shipment lines as consumed stock.

A reservation line's stock item must match the product on its order line; the order line must belong to the same order as the reservation. For each order line, total allocation at reservation creation must equal its ordered quantity. Each shipment line must reference the corresponding order line and reservation line, and the shipment warehouse must match the stock item warehouse. Enforce these relationships transactionally or with composite foreign keys.

### 8.2 Reservation lifecycle

```mermaid
stateDiagram-v2
    [*] --> ACTIVE
    ACTIVE --> CONFIRMED: Eligible payment captured before deadline
    ACTIVE --> EXPIRED: Deadline reached
    ACTIVE --> CANCELLED: Cancel order
    CONFIRMED --> CANCELLED: Cancel before any dispatch
    CONFIRMED --> CONFIRMED: Partial dispatch
    CONFIRMED --> FULFILLED: All allocated units dispatched
    CANCELLED --> [*]
    EXPIRED --> [*]
    FULFILLED --> [*]
```

| Operation | Preconditions                                                      | Effects                                                                |
| --------- | ------------------------------------------------------------------ | ---------------------------------------------------------------------- |
| Create    | Valid nonempty lines; all stock available                          | ACTIVE; allocate stock; record movement                                |
| Confirm   | ACTIVE; `now < expiresAt`; eligible payment outcome                | CONFIRMED; no stock delta                                              |
| Expire    | ACTIVE; `now >= expiresAt`                                         | EXPIRED; release all allocated stock                                   |
| Cancel    | ACTIVE before deadline, or CONFIRMED before dispatch               | CANCELLED; release outstanding stock; coordinate refund/void if needed |
| Dispatch  | CONFIRMED; positive quantity within remaining confirmed allocation | Consume stock; remain CONFIRMED or become FULFILLED                    |

If an ACTIVE reservation is already past the deadline, the expiry operation takes precedence over cancellation. No terminal state can be reopened. Retries of completed commands must not repeat the stock effect.

### 8.3 Other lifecycle policies

| Aggregate     | Successful path                                                     | Failure / alternate paths                                                                  |
| ------------- | ------------------------------------------------------------------- | ------------------------------------------------------------------------------------------ |
| PurchaseOrder | DRAFT → SUBMITTED → APPROVED → PARTIALLY_RECEIVED → RECEIVED        | APPROVED may go directly to RECEIVED; cancel only before any receipt                       |
| Order         | PENDING → RESERVED → PAID → PARTIALLY_SHIPPED → SHIPPED → COMPLETED | PAID may go directly to SHIPPED; cancel before any dispatch; expire unpaid RESERVED orders |
| Payment       | PENDING → AUTHORIZED → CAPTURED                                     | FAILED, VOIDED; PARTIALLY_REFUNDED / REFUNDED after confirmed refunds                      |
| Shipment      | PENDING → PREPARING → DISPATCHED → IN_TRANSIT → DELIVERED           | CANCELLED before dispatch; direct delivery after dispatch may be allowed                   |

Payment refunds have their own PENDING, SUCCEEDED and FAILED outcomes. Payment is not REFUNDED until the full captured amount is successfully returned. An order is COMPLETED only when all ordered quantities have been delivered. History records should be appended in the same transaction as the state change.

## 9. CQRS design

CQRS separates business intentions that change state from queries that retrieve information. It does not require separate databases, event sourcing or asynchronous command dispatch.

### 9.1 Shared handler contracts

```java
public interface CommandHandler<C, R> {
    R handle(C command);
}

public interface QueryHandler<Q, R> {
    R handle(Q query);
}
```

Use immutable Java records for commands, queries and response DTOs. Controllers translate HTTP input into commands/queries and map results to HTTP responses. Commands should express intent rather than expose arbitrary entity setters.

| Domain      | Candidate commands                                                                | Candidate queries                                                |
| ----------- | --------------------------------------------------------------------------------- | ---------------------------------------------------------------- |
| Catalog     | CreateProduct, ChangeProductPrice, DeactivateProduct, CreateCategory, CreateBrand | GetProduct, SearchProducts                                       |
| Inventory   | RegisterWarehouse, RegisterStockItem, ReceiveStock, AdjustStock                   | GetAvailability, ListStockItems, GetStockMovements               |
| Procurement | RegisterSupplier, CreatePurchaseOrder, ApprovePurchaseOrder, ReceivePurchaseOrder | GetPurchaseOrder, ListSuppliers                                  |
| Customer    | RegisterCustomer, AddAddress, ChangeDefaultAddress                                | GetCustomer, ListCustomerAddresses                               |
| Order       | PlaceOrder, CancelOrder, CompleteOrder                                            | GetOrder, ListCustomerOrders, GetOrderHistory                    |
| Reservation | CreateReservation, ConfirmReservation, CancelReservation, ExpireReservation       | GetReservation, ListActiveReservations, FindExpiringReservations |
| Payment     | AuthorizePayment, CapturePayment, RecordPaymentOutcome, RequestRefund             | GetPaymentStatus, GetPaymentHistory                              |
| Fulfillment | CreateShipment, PrepareShipment, DispatchShipment, DeliverShipment                | GetShipment, TrackShipment                                       |
| Identity    | RegisterUser, AssignRole, RevokeRole, GrantPermission                             | GetUserPermissions, ListRoles                                    |

Not all commands are public endpoints. Allocation, confirmation, expiry and completion may be internal application operations orchestrated by order/payment/fulfillment handlers.

### 9.2 Write-side example

```mermaid
flowchart LR
    A[POST /orders] --> B[PlaceOrderCommand]
    B --> C[Proxied PlaceOrderHandler]
    C --> D[Order and reservation rules]
    D --> E[Inventory allocation port]
    E --> F[(PostgreSQL)]
    C --> G[Typed outcome]
    G --> H[HTTP response]
```

Representative command contracts (illustrative, not complete source files):

```java
public record PlaceOrderCommand(
    @NotNull UUID customerId,
    @NotNull UUID shippingAddressId,
    @NotEmpty List<@NotNull @Valid OrderLineInput> lines
) {}

public record OrderLineInput(
    @NotNull UUID productId,
    @NotNull UUID warehouseId,
    @Positive int quantity
) {}
```

The caller chooses the warehouse in the first implementation. Group duplicate product/warehouse entries before allocation, or reject duplicates consistently. Derive prices from the catalog rather than trusting request-provided prices. Verify authenticated customer ownership of the order and address.

### 9.3 Read-side example

```sql
SELECT p.sku, w.code AS warehouse_code,
       s.on_hand, s.allocated,
       s.on_hand - s.allocated AS available
FROM inventory.stock_items s
JOIN catalog.products p ON p.id = s.product_id
JOIN inventory.warehouses w ON w.id = s.warehouse_id
WHERE p.sku = :sku;
```

Use read-only DTO projections and pagination, with stable ordering and a unique tie-breaker. A read-only transaction is an optimization/hint, not a replacement for an application-level prohibition on query mutations. Availability queries are snapshots, not promises that later commands will succeed.

## 10. Spring AOP and cross-cutting concerns

### 10.1 Shared execution pipeline

```mermaid
flowchart TD
    A[Servlet filter: correlation ID and authentication] --> B[REST controller]
    B --> C[Logging aspect]
    C --> D[Performance aspect]
    D --> E[Authorization and validation advisors]
    E --> F[Transaction interceptor for transactional use cases]
    F --> G[Command or query handler]
    G --> H[Domain operations and ports]
```

The exact advisor order must be configured and verified with integration tests. Authorization must happen before business mutation; validation should normally happen before opening write transactions. Logging and metrics should observe the final transactional outcome, including commit failures. Never log raw passwords, tokens, payment secrets or unnecessary personal information.

| Concern           | Mechanism                                     | Proposed placement             |
| ----------------- | --------------------------------------------- | ------------------------------ |
| Logging           | `LoggingAspect`, SLF4J/MDC                    | Infrastructure pipeline        |
| Performance       | `PerformanceAspect`, Micrometer               | Infrastructure pipeline        |
| Validation        | `ValidationAspect`, Jakarta Validator         | Infrastructure pipeline        |
| Authentication    | Spring Security filter chain                  | API security                   |
| Authorization     | `@PreAuthorize` and explicit ownership checks | Application / security         |
| Transaction       | Spring `@Transactional`                       | Use-case boundary              |
| Error mapping     | `@RestControllerAdvice`, `ProblemDetail`      | API                            |
| Business auditing | Explicit stock movements and history records  | Application and persistence    |
| Idempotency       | Transactional deduplication component         | Application + platform adapter |
| Correlation ID    | Servlet filter and MDC cleanup in finally     | API filter                     |

### 10.2 Pointcuts

```java
public final class Pipeline {
    public static final String COMMANDS =
        "execution(* et.stockreserve.application.common.command.CommandHandler+.handle(..))";
    public static final String QUERIES =
        "execution(* et.stockreserve.application.common.query.QueryHandler+.handle(..))";
    public static final String HANDLERS = COMMANDS + " || " + QUERIES;
    private Pipeline() {}
}
```

Implement logging, timing and validation as reusable `@Around` advice with explicit `@Order` values. Align the actual advisor configuration with Spring Security and transaction ordering. Call `ProceedingJoinPoint.proceed()` exactly once when the request is permitted and valid; propagate errors without silently swallowing them.

### 10.3 AOP experiments

- Observe handler calls through a Spring-managed proxy versus a directly instantiated object.
- Demonstrate self-invocation bypassing proxy advice and refactor to a separate injected bean.
- Verify invalid requests never reach business logic or open a write transaction.
- Verify thrown exceptions propagate and logs record failures.
- Verify MDC values are restored/cleared when processing succeeds or fails.
- Demonstrate transaction rollback even when a later line in a multi-item allocation fails.

Keep domain invariants explicit in domain methods. AOP validation cannot replace rules that depend on current stock, state transitions or authorization against persisted resources.

## 11. Transactions, concurrency and reliability

### 11.1 Transaction boundaries

| Use case                | Changes that must commit together                                                            |
| ----------------------- | -------------------------------------------------------------------------------------------- |
| Receive purchase order  | Update received quantities, stock, movement ledger and PO status                             |
| Place order             | Order and lines, reservation and lines, stock allocations, histories and idempotency outcome |
| Confirm payment outcome | Payment state, order state, reservation confirmation when eligible, outbox event             |
| Expire reservation      | Reservation status, stock releases, order status and history                                 |
| Cancel order            | Order/reservation state, stock release, local refund intent (if needed)                      |
| Dispatch shipment       | Shipment status, stock consumption, ledger and reservation/order progress                    |

Use a single local transaction for critical state changes. External provider calls cannot be rolled back with PostgreSQL; use a persisted intent and outcome, provider idempotency keys, reconciliation and compensating operations where appropriate.

A failed typed `Result` returned normally does not automatically trigger Spring rollback. Validate before mutation where possible, or throw an appropriate rollback-triggering exception and translate it outside the transactional boundary. Do not catch and swallow an exception after a partial write.

### 11.2 Recommended concurrency strategy for the initial implementation

Use pessimistic row locking consistently for stock-changing use cases, with a fixed order for all existing affected rows:

1. Acquire the order lock when an existing order is involved.
2. Acquire the reservation lock if present, then payment or shipment locks as required (choose one consistent relative order for all handlers).
3. Acquire stock item locks in sorted stock-item ID order. Procurement commands first lock the purchase order, then sorted stock items; they do not acquire sales aggregate locks.
4. Re-read current state under lock, check invariants, apply all deltas, append ledger/history and commit.

For stock-item creation races, enforce the product/warehouse unique key and use a safe insert-or-get strategy before locking. For expiry scanning, read candidate IDs in batches, then lock and recheck each candidate in its own transaction following the same order; do not lock reservation rows first if other workflows lock orders first.

```sql
SELECT id, on_hand, allocated
FROM inventory.stock_items
WHERE id = :stock_item_id
FOR UPDATE;
```

Compare optimistic locking (`@Version`) and atomic conditional updates in separate experiments. Do not mix competing strategies casually; native SQL updates must maintain version and persistence-context consistency if versioned JPA entities also write the same rows.

```sql
-- Alternative experiment, not the primary strategy:
UPDATE inventory.stock_items
SET allocated = allocated + :quantity,
    version = version + 1,
    updated_at = NOW()
WHERE id = :stock_item_id
  AND :quantity > 0
  AND on_hand - allocated >= :quantity;
```

If zero rows are updated, distinguish a missing stock item from insufficient stock as needed. Lock/serialization failures may warrant bounded retries in a fresh transaction; do not retry permanent business rejections. Test deadlock risk and set reasonable timeouts.

### 11.3 Idempotency

- Scope keys to the authenticated principal or trusted integration client and the operation; use `UNIQUE(scope, idempotency_key)`.
- Hash a canonical validated request representation, including relevant path parameters. The same key with a different hash returns `409 Conflict`.
- Claim the key and commit the successful business outcome and replayable response in the same transaction. A conflicting concurrent request must wait for the committed outcome or receive a documented in-progress/retry response.
- Use an atomic insert-on-conflict strategy rather than relying on a uniqueness exception inside an already-aborted PostgreSQL transaction.
- Roll back the claim if the business transaction rolls back; document which failures are cached. Do not cache transient infrastructure failures.
- Retain keys for a documented retry window. Irreversible operations (e.g. payment capture or shipment dispatch) also need durable business-level uniqueness or state guards after keys expire.

### 11.4 Expiration and partial fulfillment

A scheduled worker queries ACTIVE reservations whose deadline has passed, then calls a proxied command handler. The handler locks the owning order and reservation, obtains the current time after lock acquisition, and rechecks the deadline and state before releasing stock. A confirmation that wins while eligible prevents expiration; a capture received too late goes to reconciliation/refund.

When shipping, ensure the sum of quantities in noncancelled planned shipments does not exceed the reservation line quantity; serialize shipment creation and dispatch using the owning order/reservation lock. Only dispatched shipments count as consumed stock. This initial design does not allow order cancellation after any dispatch; returns and partial cancellation are deferred.

## 12. Domain events and transactional outbox

| Event                                     | Producer    | Potential consumer      |
| ----------------------------------------- | ----------- | ----------------------- |
| ProductRegistered                         | Catalog     | Inventory setup         |
| PurchaseOrderReceived                     | Procurement | Reporting               |
| StockReceived / StockAdjusted             | Inventory   | Reporting               |
| OrderPlaced                               | Order       | Notifications           |
| StockReserved / StockReleased             | Reservation | Order reporting         |
| ReservationConfirmed / ReservationExpired | Reservation | Order notifications     |
| PaymentCaptured / PaymentRefunded         | Payment     | Finance reconciliation  |
| ShipmentDispatched / ShipmentDelivered    | Fulfillment | Tracking, notifications |
| OrderCompleted / OrderCancelled           | Order       | Reporting               |

The event is a fact that has occurred. Do not replace atomic inventory operations with eventual-consistency notifications. Store outbox rows in the same transaction as the business changes. A separate publisher polls pending events, publishes and records success. A crash after publish but before marking the row can produce duplicates: consumers must deduplicate using the event ID. Use a single publisher initially; multi-worker leases, backoff and dead-letter handling are later extensions. No broker is required for the first-week proof of concept.

## 13. API contracts

Base path: `/api/v1`. Proposed endpoints; prioritize one complete workflow instead of exposing every table as CRUD.

| Method | Endpoint                          | Purpose                        |
| ------ | --------------------------------- | ------------------------------ |
| POST   | `/categories`                     | Create category                |
| POST   | `/brands`                         | Create brand                   |
| POST   | `/products`                       | Register product               |
| GET    | `/products`                       | Search products                |
| GET    | `/products/{id}`                  | Read product                   |
| POST   | `/warehouses`                     | Register warehouse             |
| POST   | `/inventory`                      | Register stock item            |
| POST   | `/inventory/{id}/adjustments`     | Adjust stock                   |
| GET    | `/inventory/availability?sku=...` | Read available stock           |
| GET    | `/inventory/{id}/movements`       | Read movement ledger           |
| POST   | `/suppliers`                      | Register supplier              |
| POST   | `/purchase-orders`                | Create purchase order          |
| POST   | `/purchase-orders/{id}/approve`   | Approve purchase order         |
| POST   | `/purchase-orders/{id}/receipts`  | Receive goods                  |
| GET    | `/purchase-orders/{id}`           | Read procurement state         |
| POST   | `/customers`                      | Register customer              |
| POST   | `/customers/{id}/addresses`       | Add address                    |
| POST   | `/orders`                         | Place order and reserve stock  |
| GET    | `/orders/{id}`                    | Read order                     |
| GET    | `/orders`                         | List authorized orders         |
| POST   | `/orders/{id}/cancel`             | Cancel eligible order          |
| GET    | `/reservations/{id}`              | Read reservation               |
| GET    | `/reservations`                   | List authorized reservations   |
| POST   | `/orders/{id}/payments`           | Initiate simulated payment     |
| GET    | `/payments/{id}`                  | Read payment state             |
| POST   | `/payments/{id}/refunds`          | Request eligible refund        |
| POST   | `/orders/{id}/shipments`          | Prepare shipment               |
| POST   | `/shipments/{id}/dispatch`        | Dispatch shipment              |
| POST   | `/shipments/{id}/deliver`         | Record delivery                |
| GET    | `/shipments/{id}/tracking`        | Read tracking history          |
| POST   | `/users`                          | Register authorized user       |
| POST   | `/users/{id}/roles`               | Assign role                    |
| GET    | `/users/{id}/permissions`         | Read authorized permission set |

Submitting a procurement order, preparing a shipment, processing payment outcomes and other internal transitions may need additional endpoints or internal handlers before implementation is complete.

### Example request

```http
POST /api/v1/orders
Content-Type: application/json
Idempotency-Key: order-client-001
```

```json
{
  "customerId": "00000000-0000-4000-8000-000000000001",
  "shippingAddressId": "00000000-0000-4000-8000-000000000002",
  "lines": [
    {
      "productId": "00000000-0000-4000-8000-000000000003",
      "warehouseId": "00000000-0000-4000-8000-000000000004",
      "quantity": 2
    }
  ]
}
```

Return `201 Created` with `Location: /api/v1/orders/{id}` on creation. Use `200 OK` or `204 No Content` for successful transitions, and `202 Accepted` only when work is truly accepted for asynchronous processing. Expose OpenAPI documentation for actual implemented endpoints.

### Error mapping (RFC 9457 Problem Details)

| Outcome                                                                  | HTTP status           |
| ------------------------------------------------------------------------ | --------------------- |
| Invalid request or quantity                                              | 400                   |
| Missing or invalid authentication                                        | 401                   |
| Insufficient permission                                                  | 403                   |
| Missing or deliberately hidden resource                                  | 404                   |
| Insufficient stock, invalid state transition, mismatched idempotency key | 409                   |
| Temporary service or lock availability failure                           | 503 where appropriate |
| Unexpected failure                                                       | 500                   |

```json
{
  "type": "urn:stockreserve:problem:insufficient-stock",
  "title": "Insufficient stock",
  "status": 409,
  "detail": "The requested quantity cannot be allocated.",
  "instance": "/api/v1/orders",
  "correlationId": "example-correlation-id"
}
```

## 14. Security and observability

| Role                | Example permissions                         |
| ------------------- | ------------------------------------------- |
| ADMIN               | Manage system identities and configuration  |
| CATALOG_MANAGER     | Create products and change prices           |
| WAREHOUSE_MANAGER   | Receive/adjust stock and inspect movements  |
| PROCUREMENT_OFFICER | Manage suppliers and purchase orders        |
| CUSTOMER            | Place orders and inspect own resources      |
| FINANCE_OFFICER     | Manage authorized payment/refund operations |
| FULFILLMENT_OFFICER | Prepare, dispatch and track shipments       |

Use password hashing through Spring Security, method-level authorization, and explicit resource ownership checks. Do not store plaintext passwords or card data. Keep credentials outside Git. Simulated payment endpoints must not be presented as secure real-world payment processing.

Use structured logs with correlation ID, operation name, outcome and duration. Collect command latency, reservation conflict rate, expiration counts, outbox backlog and database connection metrics. Avoid unbounded metric labels such as customer IDs. Expose restricted Actuator health and metrics endpoints. Add traces and alerts as a later production-readiness milestone.

## 15. Database migrations and local development

Proposed Flyway sequence (relative to an empty database):

| Migration                               | Purpose                                              | Tables added |
| --------------------------------------- | ---------------------------------------------------- | -----------: |
| V1\_\_create_schemas.sql                | Create ten schemas                                   |            0 |
| V2\_\_create_identity.sql               | Users, roles, permissions and associations           |            5 |
| V3\_\_create_catalog.sql                | Catalog                                              |            3 |
| V4\_\_create_inventory.sql              | Warehouses, stock items and movements                |            3 |
| V5\_\_create_procurement.sql            | Suppliers and purchase orders                        |            3 |
| V6\_\_create_customer.sql               | Customers and addresses                              |            2 |
| V7\_\_create_orders.sql                 | Orders, lines and history                            |            3 |
| V8\_\_create_reservations.sql           | Reservations, lines and history                      |            3 |
| V9\_\_create_payments.sql               | Payments, transactions and refunds                   |            3 |
| V10\_\_create_fulfillment.sql           | Shipments, lines and tracking                        |            3 |
| V11\_\_create_platform.sql              | Idempotency and outbox                               |            2 |
| V12\_\_add_cross_domain_constraints.sql | Deferred foreign keys and indexes                    |            0 |
| **Total**                               | Application-owned tables (excluding Flyway metadata) |       **30** |

Create optional source columns on `stock_movements` initially, then add their foreign keys after procurement, reservation and fulfillment tables exist. Preserve existing applied migration versions; if the repository already has migrations, use the next available versions rather than rewriting applied files.

### Local commands

From the repository root (assuming Maven, Java and Docker Desktop/Engine are installed):

```bash
docker compose up -d --wait
docker compose ps
docker compose logs postgres
mvn clean verify
```

After building the executable API module, use its actual configured artifact path or your IDE to launch it. Example for a Maven multi-module build with the Spring Boot repackage goal configured:

```bash
mvn clean package
# Replace <actual-api-jar> with the generated executable JAR filename.
java -jar stockreserve-api/target/<actual-api-jar>.jar
```

The earlier local configuration used PostgreSQL host port `54332` and API port `8081`; confirm against the current Compose file before connecting. A host process uses the published port; an application running in the Compose network uses the database service name and container port `5432`. Use the configured database user, not an assumed `postgres` account.

Recommended application settings:

```yaml
spring:
  application:
    name: stockreserve-api
  datasource:
    url: ${DB_URL:jdbc:postgresql://localhost:54332/stockreserve}
    username: ${DB_USERNAME}
    password: ${DB_PASSWORD}
  jpa:
    open-in-view: false
    hibernate:
      ddl-auto: validate
  flyway:
    enabled: true
server:
  port: ${SERVER_PORT:8081}
```

Configure Flyway's migration location and schema history placement to match the actual project. Verify migration resources are on the API runtime classpath. The sample uses environment variables rather than embedding secrets.

## 16. Testing and acceptance criteria

### Test layers

| Layer              | Tools                                   | Focus                                               |
| ------------------ | --------------------------------------- | --------------------------------------------------- |
| Domain             | JUnit 5                                 | Pure Java invariants, lifecycle and arithmetic      |
| Application        | JUnit, test doubles                     | Handler decisions, cross-domain orchestration       |
| Persistence        | Testcontainers PostgreSQL               | Constraints, SQL, mapping and locks                 |
| Spring integration | Spring Boot Test                        | Proxies, advice ordering, rollback and security     |
| HTTP               | MockMvc or real HTTP integration tests  | Request contracts, status codes and Problem Details |
| Concurrency        | ExecutorService / barriers; optional k6 | Overselling, idempotency, conflicting transitions   |

### Acceptance checklist

- [ ] Multiple warehouses can store the same product; duplicate product/warehouse rows are rejected.
- [ ] Receiving goods updates stock and purchase order quantities atomically.
- [ ] A duplicate receipt does not double stock.
- [ ] An order reserves every item or rolls back entirely if any item is unavailable.
- [ ] Negative or zero quantities are rejected where positive quantities are required.
- [ ] Invalid adjustments cannot reduce physical stock below allocations.
- [ ] Confirmation does not change physical inventory; dispatch does.
- [ ] Cancellation or expiration releases stock once; terminal transitions cannot repeat side effects.
- [ ] Confirming a reservation at or after its deadline is rejected.
- [ ] A payment capture arriving after expiry is recorded for reconciliation/refund.
- [ ] Split shipments cannot exceed the confirmed allocation or use the wrong warehouse.
- [ ] Refunds cannot cumulatively exceed captured funds, including pending refund requests.
- [ ] Identical idempotency keys replay successful outcomes; different payloads conflict.
- [ ] Injected persistence failure rolls back all state, ledger and outbox changes.
- [ ] Concurrent confirm/expire and cancel/dispatch produce only legal outcomes.
- [ ] Concurrent requests against limited stock never oversell.
- [ ] Unauthenticated and unauthorized operations return appropriate errors.
- [ ] Validation, logging and metrics execute through Spring-managed handler proxies.
- [ ] A failed use case cannot leave mismatched inventory and allocation counters.

### Concurrency benchmark target

Seed exactly 100 available units; start 1,000 one-unit attempts with unique operation keys using a bounded worker pool and a synchronization barrier. Use long enough reservation deadlines to avoid expiration during the test. Assert 100 successful commits, 900 insufficient-stock outcomes, zero unexpected failures, 100 allocated units, zero available units and exactly 100 committed reservation effects. This is an acceptance target, not a measured result. If infrastructure failures occur, report them separately and verify the invariant still holds.

## 17. Seven-day implementation plan

Target: 56 focused hours. Establish the complete schema and domain boundaries, then implement a thin but working vertical slice. Full behavior for all nine domains is a subsequent milestone.

| Day | Focus                                    | Deliverable                                                                             |
| --- | ---------------------------------------- | --------------------------------------------------------------------------------------- |
| 1   | Domain modelling and database foundation | 30-table schema draft, ERD, module boundaries, core invariant tests                     |
| 2   | Catalog, inventory and procurement       | Register product/warehouse/supplier; approve and receive a purchase order               |
| 3   | Customer, order and reservation          | Register customer/address; place multi-item order atomically; read DTOs                 |
| 4   | CQRS and Spring AOP                      | Handler contracts, thin controllers, logging/validation/timing aspects, Problem Details |
| 5   | Payment and fulfillment                  | Simulated payment, confirmation and one shipment dispatch; prove stock quantity changes |
| 6   | Reliability and security                 | Row locks, idempotency, expiration worker and basic role checks                         |
| 7   | Integration and evidence                 | Run vertical workflow, rollback and concurrency tests; document measured results        |

If time runs short, prioritize the order/reservation/inventory vertical slice, proxy integration tests and database concurrency tests over CRUD breadth. Do not call the system production-ready after merely creating tables or scaffolding handlers.

Suggested branch: `feature/domain-foundation`. Suggested commits:

```text
chore: establish modular architecture
feat(database): add enterprise relational schema
feat(domain): implement stock and reservation invariants
feat(application): implement CQRS order placement
feat(infrastructure): add handler AOP pipeline
feat(reliability): protect concurrent allocations and retries
test: verify end-to-end stock reservation workflow
docs: document architecture and engineering decisions
```

## 18. Architecture decisions and limitations

| ADR | Decision                                                 | Rationale / trade-off                                                             |
| --- | -------------------------------------------------------- | --------------------------------------------------------------------------------- |
| 001 | Modular monolith with one PostgreSQL database            | Enables atomic multi-domain changes; independent deployment is deferred           |
| 002 | Nine business modules, ten PostgreSQL schemas            | Clear ownership without distributed infrastructure                                |
| 003 | Separate domain objects and persistence entities         | Protect domain from framework coupling; introduces mapping overhead               |
| 004 | CQRS with shared database                                | Independent read DTOs and write behavior without replication complexity           |
| 005 | Confirmation retains allocations until dispatch          | Accurately separates sales commitments from physical stock                        |
| 006 | Pessimistic locking as initial strategy                  | Easier correctness reasoning; introduces contention and lock ordering needs       |
| 007 | One reservation per order                                | Simplifies lifecycle; expired orders cannot be re-reserved                        |
| 008 | Idempotency records and append-only movement ledger      | Reliable retries and traceability; requires retention and reconciliation policies |
| 009 | Simulated payment gateway                                | Practises workflow and failure handling without real financial integration        |
| 010 | Transactional outbox for noncritical asynchronous events | Durable intent; at-least-once delivery requires consumer deduplication            |

### Open design items

- Exact DDL, migrations and index definitions must be implemented and validated against PostgreSQL; this document is a design reference, not executable schema SQL.
- The payment state machine, reconciliation workflow, provider-specific uniqueness and refund policies need additional implementation detail before real payment integration.
- Formalize address ownership constraints, multi-currency rules, history retention, permissions, and outbox retry/dead-letter policies.
- Partial shipment preparation, delivery ordering and allocation consistency require transactional tests; cancellation after partial dispatch is intentionally unsupported.
- The 30-table model excludes Flyway metadata, returns, separate receiving documents and other future extensions.
- No source repository was inspected and no tests were executed to produce this document. Align the proposed package names, migration numbering, configuration and endpoint contracts with the actual repository.

---

**Core mental model:** CQRS selects the business operation; AOP surrounds its execution; the domain determines what is legal; the application coordinates collaboration; transactions make related changes atomic; PostgreSQL preserves durable state; tests demonstrate correctness under failure and competition.

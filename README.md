# StockReserve API — two-day engineering practice

A deliberately unfinished multi-module Java / Spring Boot backend. It scaffolds the mechanics, not the solution. Use the TODO D1 and TODO D2 comments as your work queue.

## Prerequisites
- JDK 21 or later (Java 25 works; set `<java.version>25</java.version>` if you want to target it).
- Maven 3.9+, Docker with Compose, IDE. Maven wrapper is not included.
- Internet access for the first Maven dependency download.

## Start (Windows PowerShell or Git Bash)
From the extracted stockreserve-api directory:

```sh
docker compose up -d --wait
mvn clean install
mvn -pl stockreserve-api spring-boot:run
```

Or run `java -jar stockreserve-api/target/stockreserve-api-0.0.1-SNAPSHOT.jar` after the build.

Check http://localhost:8081/actuator/health, then open http://localhost:8081/ to reach Scalar. Business endpoints intentionally respond with HTTP 501 until implemented. Unsupported version returns 404 at baseline because native versioning is a TODO. The initial domain test is a smoke test only; disabled tests must be enabled as you implement them.

PostgreSQL runs on localhost:5432 (local development credentials in compose and YAML). Override DB_URL, DB_USER, DB_PASSWORD or SERVER_PORT when necessary. Stop via `docker compose down`. `docker compose down -v` deletes the practice database and resets seed data next run; do not use on valuable data.

## Architecture

```text
api -> application -> domain
api -> infrastructure -> application
```

The application owns ports, use cases and typed outcomes; infrastructure owns JPA and Flyway; API owns HTTP mapping, versioning and global exception translation. The domain module has no Spring/JPA dependencies. Spring entry point sits at et.stockreserve to discover all modules.

## Day 1 — working business logic (8 hours)
1. 1h: run starter, inspect modules, verify schema and demo data.
2. 2h: implement domain invariants, Result factories, error codes, mapper/accessors and port adapters.
3. 3h: implement reserve/confirm/cancel and read handlers, transaction boundaries and controller mappings.
4. 2h: enable tests and exercise valid, duplicate, missing and insufficient-stock requests.

## Day 2 — API hardening (8 hours)
1. 2h: replace literal paths with native Spring MVC version configuration and v1/v2 DTO contracts, deprecation and supported-version headers.
2. 2h: build validation and logging aspects around RequestHandler, test order and proxy behavior.
3. 1h: global ProblemDetail and typed business error HTTP mapping.
4. 1h: grouped OpenAPI and migration policy.
5. 2h: HTTP tests, concurrency experiment, evidence and final commit.

## Business rules
Reserve reduces available stock but not total stock. Confirm reduces total stock, not available stock; cancel restores available stock. Only RESERVED can transition to CONFIRMED or CANCELLED. Stock must satisfy 0 <= available <= total. Customer IDs are synthetic positive numbers; no Customer entity or external service is needed. Duplicate means same customer/product with an active RESERVED reservation. Product seed data is local training data.

All stock and reservation mutations must be atomic. The schema provides a unique partial index, quantity/status checks and an optimistic version column. These alone do NOT solve overselling or simultaneous transitions: design the transaction/locking strategy and test it. Use a consistent lock order, or optimistic version conflict handling with rollback, and map expected conflicts appropriately.

## API target

| Method | Path | Success |
|---|---|---|
| GET | /api/v1/products | 200, items + totalCount |
| GET | /api/v2/products | 200, data + meta + links |
| POST | /api/v2/reservations | 201 + Location |
| GET | /api/v2/reservations/{id} | 200 |
| POST | /api/v2/reservations/{id}/confirm | 200 |
| POST | /api/v2/reservations/{id}/cancel | 200 |

Use stable DTOs instead of exposing domain or JPA models as your wire contract. Expected business failures use Result.Failure; input failures use 400 ProblemDetail; unknown resources 404; state conflicts 409; unexpected failures 500. Do not catch every exception as a business result.

See `docs/ACCEPTANCE.md` and `requests/stockreserve.http` for target behavior. No frontend, auth, payments or broker in this exercise. Do not deploy this starter to the public internet.

## Suggested commits
- chore: initialize multi-module project
- feat: implement reservation domain and persistence
- feat: add CQRS handlers and API endpoints
- feat: add versioning and deprecation strategy
- feat: add validation and logging pipeline
- test: verify contracts and reservation invariants

## Verification status of supplied starter
POM XML and pure Java domain sources checked during generation. Maven dependency resolution, full compilation, PostgreSQL startup and integration tests were not run in the generation environment (Maven, Docker and network access unavailable). Run the setup commands locally before implementation.

# Acceptance criteria

## Business behavior
- [ ] Reserve 30 of 100 units: 201, total=100, available=70, status RESERVED; Location points to reservation resource.
- [ ] Negative quantity or blank SKU: 400 ProblemDetail with errors map; handler does not execute.
- [ ] Unknown SKU or reservation: 404; machine-readable type/code.
- [ ] Duplicate active reservation or insufficient stock: 409, no mutation.
- [ ] Cancel RESERVED: 200, restores available stock; total stays the same.
- [ ] Confirm RESERVED: 200, decreases total stock by quantity; available stays the same.
- [ ] Repeated or invalid transition: 409, no mutation.
- [ ] GET product list v1/v2 reads same data via same query handler; response shapes differ.

## API and pipeline
- [ ] V1 returns items and totalCount; includes Deprecation, Sunset and successor-version Link.
- [ ] V2 returns data, meta and links; no deprecation or sunset headers.
- [ ] Unsupported v3: 400. OpenAPI groups v1/v2 have actual paths.
- [ ] Logging order 1 wraps validation order 2; invalid input logged; MDC cleaned up.
- [ ] Reverse aspect order and observe rejected requests; restore correct order.
- [ ] Instantiate handler with new and explain why Spring AOP is bypassed.
- [ ] Unexpected failure: safe 500 with error ID; standard MVC 400/404/405 still correct.
- [ ] Enable and complete disabled tests. Add integration tests for persistence and HTTP.
- [ ] `mvn clean verify` passes; save HTTP headers and log samples under docs/evidence.

## Concurrency stretch (required before claiming production stock safety)
- [ ] Two concurrent requests for SKU-003 (one unit), different customers: exactly one 201 and one 409; no oversell.
- [ ] Duplicate concurrent requests cannot create two active reservations. Translate unique-index violation to 409.
- [ ] Stock and reservation writes roll back together; simultaneous confirm/cancel cannot both succeed.

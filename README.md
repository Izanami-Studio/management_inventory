# Inventory Service (Intentionally Flawed)

A small Spring Boot service that manages product inventory for an e-commerce
platform. It is functional and realistic, but it contains an **intentional
concurrency bug** in the stock-decrement flow. The bug is **not** fixed; it is
left as an exercise.

---

## 1. Project Overview

The service exposes a REST API to:

- Create products with an initial stock level.
- Retrieve a product by id.
- Overwrite a product's stock.
- Decrement a product's stock (e.g. when an order is placed).

Stack:

- Java 17, Spring Boot 3.3.x, Maven
- Spring Web, Spring Data JPA, Bean Validation
- H2 in-memory database
- Lombok
- springdoc-openapi (Swagger UI)
- JUnit 5 + Mockito for tests

---

## 2. Business Rules

- Each product has an `id`, `name`, and an integer `stock`.
- **Stock must not go below zero.**
- On decrement:
    1. The current stock is read from the database.
    2. If `current < requested` → return `409 Conflict` (`INSUFFICIENT_STOCK`).
    3. Otherwise `current - requested` is written back.
- `PUT /products/{id}/stock` overwrites the stock (administrative operation).

---

## 3. Known Issue (CRITICAL)

**The decrement is NOT atomic.** The service performs a classic
read-modify-write cycle with no locking, no `@Version`, no row-level lock, and
no retry:

```
1. SELECT stock FROM products WHERE id = ?
2. Validate in application code: stock >= quantity
3. UPDATE products SET stock = stock - quantity WHERE id = ?
```

Two threads can execute steps 1–2 interleaved and both pass validation on the
same observed value. The second write overwrites the first (lost update), so:

- Stock can become **negative**.
- The `stock >= 0` invariant can be **violated**.
- Responses to clients may report stock levels that never actually existed.

This is intentional. Logs are verbose around the decrement path (see
`ProductService#decrementStock`) to make the race observable.

---

## 4. Example Bug Scenario

Initial state: product `id=2`, `stock=1`.

Two concurrent `POST /products/2/decrement` requests arrive with `quantity=1`:

| Time | Thread A                          | Thread B                          |
|------|-----------------------------------|-----------------------------------|
| t0   | read stock → 1                    |                                   |
| t1   |                                   | read stock → 1                    |
| t2   | validate 1 >= 1 → ok              |                                   |
| t3   |                                   | validate 1 >= 1 → ok              |
| t4   | write stock = 0                   |                                   |
| t5   |                                   | write stock = 0 (lost update)     |

In the worst interleaving with larger quantities or repeated runs, final stock
can end up **negative** (e.g. `-1`), because both threads decrement from the
same stale read.

Single-threaded behavior is correct: sequential calls behave as specified.

---

## 5. Technical Limitations

- **No locking.** Neither optimistic (`@Version`) nor pessimistic
  (`SELECT ... FOR UPDATE`, `@Lock`) locking is used.
- **No atomic SQL update.** There is no
  `UPDATE ... SET stock = stock - ? WHERE id = ? AND stock >= ?` guard.
- **No transaction isolation tuning for concurrency.** The default isolation
  is used; the read and the write are in the same transaction but nothing
  prevents two transactions from reading the same row value.
- **No retries** on conflict.
- **No distributed coordination** (no Redis lock, no queue, no outbox).
- **No idempotency keys** on decrement — retries by clients compound the bug.
- Validation is minimal. Error responses are simple JSON maps.

---

## 6. Exercise Hooks

Suggested ways to fix the bug, in increasing order of invasiveness:

1. **Atomic SQL update** — add a repository method:
   ```java
   @Modifying
   @Query("UPDATE Product p SET p.stock = p.stock - :q " +
          "WHERE p.id = :id AND p.stock >= :q")
   int tryDecrement(@Param("id") Long id, @Param("q") int q);
   ```
   Treat a return value of `0` as `INSUFFICIENT_STOCK`.
2. **Optimistic locking** — add `@Version private Long version;` to `Product`,
   catch `OptimisticLockingFailureException`, and retry.
3. **Pessimistic locking** — use
   `@Lock(LockModeType.PESSIMISTIC_WRITE)` on a repository `findById` variant.
4. **Serialize per-product** — a per-id lock (e.g. `ConcurrentHashMap<Long, Lock>`)
   for single-instance deployments, or a distributed lock otherwise.
5. **Consistency improvements** — idempotency keys on decrement, outbox
   pattern for order events, bounded retries with backoff.

---

## Running

```bash
./mvnw spring-boot:run
```

Endpoints:

- `POST /products` — create product
- `GET /products/{id}` — fetch product
- `PUT /products/{id}/stock` — overwrite stock
- `POST /products/{id}/decrement` — decrement stock

Swagger UI: <http://localhost:8080/swagger-ui.html>
OpenAPI JSON: <http://localhost:8080/v3/api-docs>
H2 console: <http://localhost:8080/h2-console> (JDBC URL `jdbc:h2:mem:inventorydb`)

Preloaded data (see `src/main/resources/data.sql`):

| id | name                     | stock |
|----|--------------------------|-------|
| 1  | Sample Widget            | 5     |
| 2  | Limited Edition Gadget   | 1     |
| 3  | Bulk Item                | 100   |

### Example requests

```bash
curl -X POST http://localhost:8080/products \
  -H 'Content-Type: application/json' \
  -d '{"name":"Thing","stock":10}'

curl http://localhost:8080/products/1

curl -X PUT http://localhost:8080/products/1/stock \
  -H 'Content-Type: application/json' \
  -d '{"stock":7}'

curl -X POST http://localhost:8080/products/1/decrement \
  -H 'Content-Type: application/json' \
  -d '{"quantity":2}'
```

---

## Tests

```bash
./mvnw test
```

Unit tests cover: create product, successful decrement, insufficient stock,
product not found. **Concurrency is not tested**, per the exercise spec.

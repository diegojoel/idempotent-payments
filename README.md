# Idempotent Payments

Production-like payment service — Java 21, Spring Boot, Kafka, idempotency, transactional outbox, tests & CI.

## What this is

A small, production-like payment service demonstrating three patterns from mission-critical transactional systems, rebuilt as open code: **idempotency**, **transactional outbox**, and **safe retries** (a definitive decline is not a temporary failure).

Charging a card twice is not a small bug. If the response is lost after a charge succeeds, a naive retry charges again. This service makes the retry safe.

## Architecture

```mermaid
flowchart LR
  Client -->|POST /payments + Idempotency-Key| API[Payment API]
  API -->|one transaction| DB[(PostgreSQL)]
  DB -->|outbox publisher| Kafka[payment.processed.v1]
  Kafka --> Consumer[Idempotent consumer]
```

1. `POST /payments` requires an `Idempotency-Key` header.
2. Same key + same payload returns the stored payment — no second charge.
3. Same key + different payload returns `409 Conflict` (RFC 9457 Problem Details).
4. Payment, idempotency key and outbox event are written in one transaction.
5. A publisher sends outbox events to Kafka; the consumer dedupes by payload.

### Code structure

```text
dev.diegojoel.payments
├── config/               Spring configuration (scheduling)
├── controller/           REST controllers (HTTP boundary only)
├── dto/
│   ├── request/          Inbound payloads (CreatePaymentRequest)
│   └── response/         Outbound payloads (PaymentResponse)
├── service/              Business rules (PaymentService, CreatePaymentCommand)
├── model/
│   ├── entity/           JPA entities (Payment, IdempotencyKey, OutboxEvent)
│   └── enums/            PaymentStatus
├── repository/           Spring Data JPA repositories
├── exception/            Domain exceptions + GlobalExceptionHandler (Problem Details)
├── gateway/              PaymentGateway port + FakePaymentGateway (demos/tests)
└── messaging/            OutboxPublisher + idempotent Kafka consumer
```

Classic layered flow: `controller` → `service` → `repository` / `gateway`,
with DTOs at the HTTP boundary and entities never exposed directly.

## Run it

```bash
docker compose up --build
curl -i -X POST localhost:8080/payments -H 'Content-Type: application/json' \
  -H 'Idempotency-Key: order-1001' -d '{"amount":10.00,"currency":"USD"}'
# Repeat the exact same request: same paymentId, no second charge.
```

On Windows PowerShell, use `curl.exe` (plain `curl` is an alias) and escape the JSON quotes:
`curl.exe -i -X POST localhost:8080/payments -H "Content-Type: application/json" -H "Idempotency-Key: order-1001" -d '{\"amount\":10.00,\"currency\":\"USD\"}'`

Fake gateway outcomes (deterministic, for demos/tests): amounts ending in `.99` are definitively **DECLINED** (never retried); `.98` is temporarily unavailable and stays **PENDING** for retry; anything else is **APPROVED**.

Swagger UI: http://localhost:8080/swagger-ui.html · Health: http://localhost:8080/actuator/health

## Design decisions

1. **Idempotency in the database, not a cache** — a unique key plus a SHA-256 payload hash survives restarts; the key is inserted and flushed before charging, so a concurrent duplicate fails on the unique constraint before it can charge again, and its retry replays the stored payment.
2. **Outbox instead of dual-write** — publishing to Kafka inside the DB transaction can create ghost events or payments without events; the outbox avoids both.
3. **Decline ≠ failure** — retrying a declined card is a bug; retrying a timeout with idempotency is recovery.

## Tests

```bash
mvn test
```

Integration tests (H2 in PostgreSQL mode) prove: replay returns the same payment with a single row, key reuse with a different payload conflicts, definitive decline is not pending, and temporary unavailability stays pending.

## What I would do next in production

OAuth2/API-key auth, schema registry for events, DLQ with alerting, partition strategy, load tests, and Testcontainers (PostgreSQL + Kafka) in CI.

## Author

Diego Joel Pilger — Senior Java Engineer, Brazil (UTC-3). https://www.linkedin.com/in/diegojoel

MIT License.

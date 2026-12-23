CREATE TABLE payments (
    id         UUID PRIMARY KEY,
    amount     NUMERIC(19, 2) NOT NULL,
    currency   VARCHAR(3)     NOT NULL,
    status     VARCHAR(20)    NOT NULL,
    created_at TIMESTAMPTZ    NOT NULL
);

CREATE TABLE idempotency_keys (
    idempotency_key VARCHAR(255) PRIMARY KEY,
    payload_hash    VARCHAR(255) NOT NULL,
    payment_id      UUID         NOT NULL
);

CREATE TABLE outbox_events (
    id           UUID PRIMARY KEY,
    payment_id   UUID          NOT NULL,
    payload      VARCHAR(4000) NOT NULL,
    published_at TIMESTAMPTZ,
    created_at   TIMESTAMPTZ   NOT NULL
);

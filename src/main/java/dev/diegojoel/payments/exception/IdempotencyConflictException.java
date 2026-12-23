package dev.diegojoel.payments.exception;

/**
 * The same idempotency key was reused with a different payload.
 * Mapped to {@code 409 Conflict} at the API boundary.
 */
public class IdempotencyConflictException extends RuntimeException {

    public IdempotencyConflictException(String idempotencyKey) {
        super("Idempotency-Key reused with different payload: " + idempotencyKey);
    }
}

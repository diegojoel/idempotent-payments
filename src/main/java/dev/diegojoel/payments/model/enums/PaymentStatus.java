package dev.diegojoel.payments.model.enums;

/**
 * Lifecycle of a payment attempt.
 *
 * <p>{@link #DECLINED} is a definitive answer from the gateway and must never
 * be retried. {@link #PENDING} means the outcome is unknown or temporarily
 * unavailable, so a retry protected by the idempotency key is safe.
 */
public enum PaymentStatus {
    PENDING,
    APPROVED,
    DECLINED,
    FAILED
}

package dev.diegojoel.payments.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.util.Objects;
import java.util.UUID;

/**
 * Reservation of a client-supplied idempotency key.
 *
 * <p>The key is persisted and flushed before the gateway is called, so a
 * concurrent duplicate fails on the primary key instead of charging twice.
 * The payload hash distinguishes a legitimate replay (same key, same payload)
 * from key reuse with a different payload, which is a conflict.
 */
@Entity
@Table(name = "idempotency_keys")
public class IdempotencyKey {

    // The column is not named "key": KEY is a reserved word in H2 (used by tests).
    @Id
    @Column(name = "idempotency_key", nullable = false, length = 255)
    private String key;

    @Column(nullable = false)
    private String payloadHash;

    @Column(nullable = false)
    private UUID paymentId;

    protected IdempotencyKey() {
        // Required by JPA.
    }

    public IdempotencyKey(String key, String payloadHash, UUID paymentId) {
        this.key = Objects.requireNonNull(key, "key");
        this.payloadHash = Objects.requireNonNull(payloadHash, "payloadHash");
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId");
    }

    public boolean matchesPayload(String candidatePayloadHash) {
        return payloadHash.equals(candidatePayloadHash);
    }

    public String getKey() {
        return key;
    }

    public String getPayloadHash() {
        return payloadHash;
    }

    public UUID getPaymentId() {
        return paymentId;
    }
}

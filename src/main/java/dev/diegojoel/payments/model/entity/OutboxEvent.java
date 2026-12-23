package dev.diegojoel.payments.model.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Transactional outbox row: written in the same transaction as the payment,
 * published to Kafka afterwards by the outbox publisher. This avoids the
 * dual-write problem (payment without event, or event without payment).
 */
@Entity
@Table(name = "outbox_events")
public class OutboxEvent {

    @Id
    private UUID id;

    @Column(nullable = false)
    private UUID paymentId;

    @Column(nullable = false, length = 4000)
    private String payload;

    private Instant publishedAt;

    @Column(nullable = false)
    private Instant createdAt;

    protected OutboxEvent() {
        // Required by JPA.
    }

    public OutboxEvent(UUID id, UUID paymentId, String payload) {
        this.id = Objects.requireNonNull(id, "id");
        this.paymentId = Objects.requireNonNull(paymentId, "paymentId");
        this.payload = Objects.requireNonNull(payload, "payload");
        this.createdAt = Instant.now();
    }

    public void markAsPublished(Instant publishedAt) {
        this.publishedAt = Objects.requireNonNull(publishedAt, "publishedAt");
    }

    public UUID getId() {
        return id;
    }

    public UUID getPaymentId() {
        return paymentId;
    }

    public String getPayload() {
        return payload;
    }

    public Instant getPublishedAt() {
        return publishedAt;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

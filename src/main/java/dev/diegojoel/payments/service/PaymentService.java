package dev.diegojoel.payments.service;

import dev.diegojoel.payments.exception.IdempotencyConflictException;
import dev.diegojoel.payments.gateway.PaymentGateway;
import dev.diegojoel.payments.gateway.PaymentGateway.ChargeOutcome;
import dev.diegojoel.payments.model.entity.IdempotencyKey;
import dev.diegojoel.payments.model.entity.OutboxEvent;
import dev.diegojoel.payments.model.entity.Payment;
import dev.diegojoel.payments.model.enums.PaymentStatus;
import dev.diegojoel.payments.repository.IdempotencyKeyRepository;
import dev.diegojoel.payments.repository.PaymentRepository;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;

/**
 * Creates payments exactly once per idempotency key.
 *
 * <p>Order of operations inside the transaction matters:
 * <ol>
 *   <li>Replay: if the key exists with the same payload hash, return the
 *       stored payment without charging again; a different payload is a
 *       conflict.</li>
 *   <li>Reserve: persist and flush the key <em>before</em> charging, so a
 *       concurrent duplicate fails on the primary key before it can charge
 *       a second time. Its retry then replays the stored payment.</li>
 *   <li>Charge, then persist the payment and its outbox event in the same
 *       transaction.</li>
 * </ol>
 */
@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final EntityManager entityManager;
    private final PaymentGateway paymentGateway;

    public PaymentService(PaymentRepository paymentRepository,
                          IdempotencyKeyRepository idempotencyKeyRepository,
                          EntityManager entityManager,
                          PaymentGateway paymentGateway) {
        this.paymentRepository = paymentRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.entityManager = entityManager;
        this.paymentGateway = paymentGateway;
    }

    @Transactional
    public Payment createPayment(String idempotencyKey, CreatePaymentCommand command) {
        String normalizedCurrency = command.currency().toUpperCase(Locale.ROOT);
        String payloadHash = hashPayload(command.amount(), normalizedCurrency);

        Optional<Payment> replayedPayment =
                findReplay(idempotencyKey, payloadHash);
        if (replayedPayment.isPresent()) {
            return replayedPayment.get();
        }

        UUID paymentId = UUID.randomUUID();
        reserveIdempotencyKey(idempotencyKey, payloadHash, paymentId);

        ChargeOutcome chargeOutcome =
                paymentGateway.charge(command.amount(), normalizedCurrency);
        Payment payment = new Payment(
                paymentId,
                command.amount(),
                normalizedCurrency,
                toPaymentStatus(chargeOutcome));

        entityManager.persist(payment);
        entityManager.persist(new OutboxEvent(
                UUID.randomUUID(),
                payment.getId(),
                paymentProcessedPayload(payment)));

        return payment;
    }

    private Optional<Payment> findReplay(String idempotencyKey, String payloadHash) {
        return idempotencyKeyRepository.findById(idempotencyKey)
                .map(existingKey -> {
                    if (!existingKey.matchesPayload(payloadHash)) {
                        throw new IdempotencyConflictException(idempotencyKey);
                    }
                    return paymentRepository.findById(existingKey.getPaymentId())
                            .orElseThrow(() -> new IllegalStateException(
                                    "Idempotency key references a missing payment: "
                                            + existingKey.getPaymentId()));
                });
    }

    private void reserveIdempotencyKey(String idempotencyKey,
                                       String payloadHash,
                                       UUID paymentId) {
        // persist (not save/merge, which would overwrite) + flush, so the
        // unique-key violation surfaces here, before any charge happens.
        entityManager.persist(new IdempotencyKey(idempotencyKey, payloadHash, paymentId));
        entityManager.flush();
    }

    private PaymentStatus toPaymentStatus(ChargeOutcome chargeOutcome) {
        return switch (chargeOutcome) {
            case APPROVED -> PaymentStatus.APPROVED;
            // Definitive refusal: retrying a declined card is a bug.
            case DECLINED -> PaymentStatus.DECLINED;
            // Temporary unavailability: stays pending for a safe retry.
            case UNAVAILABLE -> PaymentStatus.PENDING;
        };
    }

    private String paymentProcessedPayload(Payment payment) {
        return "{\"paymentId\":\"" + payment.getId()
                + "\",\"status\":\"" + payment.getStatus() + "\"}";
    }

    /**
     * SHA-256 over the normalized payload. The amount scale is normalized so
     * {@code 10.0} and {@code 10.00} are the same payload, not a conflict.
     */
    static String hashPayload(BigDecimal amount, String currency) {
        String normalizedPayload =
                amount.stripTrailingZeros().toPlainString() + "|" + currency;
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(normalizedPayload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available", exception);
        }
    }
}

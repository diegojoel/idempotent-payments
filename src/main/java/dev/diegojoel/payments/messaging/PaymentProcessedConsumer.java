package dev.diegojoel.payments.messaging;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Idempotent consumer for {@code payment.processed.v1}.
 *
 * <p>The outbox publisher delivers at-least-once, so duplicates are expected
 * and must be harmless: each payload is processed only the first time it is
 * seen. In production this dedupe set would live in the database (unique
 * constraint on the event/payment id), not in memory.
 */
@Component
public class PaymentProcessedConsumer {

    private static final Logger LOGGER =
            LoggerFactory.getLogger(PaymentProcessedConsumer.class);

    private final Set<String> processedPayloads = ConcurrentHashMap.newKeySet();

    @KafkaListener(
            topics = OutboxPublisher.PAYMENT_PROCESSED_TOPIC,
            groupId = "payments-projection")
    public void onPaymentProcessed(String payload) {
        boolean firstDelivery = processedPayloads.add(payload);
        if (firstDelivery) {
            LOGGER.info("payment processed {}", payload);
        }
    }
}

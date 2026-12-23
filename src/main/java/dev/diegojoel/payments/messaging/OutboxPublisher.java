package dev.diegojoel.payments.messaging;

import dev.diegojoel.payments.model.entity.OutboxEvent;
import dev.diegojoel.payments.repository.OutboxEventRepository;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Polls the transactional outbox and publishes pending events to Kafka.
 *
 * <p>An event is marked as published only after the broker acknowledges it.
 * If publishing fails, the transaction rolls back and the event is retried
 * on the next poll — at-least-once delivery, which is why the consumer must
 * be idempotent.
 */
@Component
public class OutboxPublisher {

    static final String PAYMENT_PROCESSED_TOPIC = "payment.processed.v1";
    private static final Duration BROKER_ACK_TIMEOUT = Duration.ofSeconds(10);

    private final OutboxEventRepository outboxEventRepository;
    private final KafkaTemplate<String, String> kafkaTemplate;

    public OutboxPublisher(OutboxEventRepository outboxEventRepository,
                           KafkaTemplate<String, String> kafkaTemplate) {
        this.outboxEventRepository = outboxEventRepository;
        this.kafkaTemplate = kafkaTemplate;
    }

    @Scheduled(
            fixedDelayString = "${outbox.poll-ms:1000}",
            initialDelayString = "${outbox.poll-ms:1000}")
    @Transactional
    public void publishPendingEvents() throws Exception {
        List<OutboxEvent> pendingEvents =
                outboxEventRepository.findTop50ByPublishedAtIsNullOrderByCreatedAtAsc();

        for (OutboxEvent pendingEvent : pendingEvents) {
            publishEvent(pendingEvent);
        }
    }

    private void publishEvent(OutboxEvent event) throws Exception {
        // Wait for the broker ack before marking the event as published.
        kafkaTemplate
                .send(PAYMENT_PROCESSED_TOPIC,
                        event.getPaymentId().toString(),
                        event.getPayload())
                .get(BROKER_ACK_TIMEOUT.toSeconds(), TimeUnit.SECONDS);

        event.markAsPublished(Instant.now());
        outboxEventRepository.save(event);
    }
}

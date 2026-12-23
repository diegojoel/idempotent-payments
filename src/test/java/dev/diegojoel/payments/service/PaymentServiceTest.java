package dev.diegojoel.payments.service;

import dev.diegojoel.payments.exception.IdempotencyConflictException;
import dev.diegojoel.payments.model.entity.Payment;
import dev.diegojoel.payments.model.enums.PaymentStatus;
import dev.diegojoel.payments.repository.IdempotencyKeyRepository;
import dev.diegojoel.payments.repository.OutboxEventRepository;
import dev.diegojoel.payments.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.TestPropertySource;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@TestPropertySource(properties = {
        "spring.datasource.url=jdbc:h2:mem:test;MODE=PostgreSQL;DB_CLOSE_DELAY=-1",
        "spring.datasource.username=sa",
        "spring.datasource.password=",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.flyway.enabled=false",
        "spring.kafka.listener.auto-startup=false",
        "outbox.poll-ms=3600000"
})
class PaymentServiceTest {

    @Autowired
    private PaymentService paymentService;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private IdempotencyKeyRepository idempotencyKeyRepository;

    @Autowired
    private OutboxEventRepository outboxEventRepository;

    @BeforeEach
    void cleanDatabase() {
        outboxEventRepository.deleteAll();
        idempotencyKeyRepository.deleteAll();
        paymentRepository.deleteAll();
    }

    @Test
    void replayReturnsSamePaymentWithoutSecondCharge() {
        CreatePaymentCommand command =
                new CreatePaymentCommand(new BigDecimal("10.00"), "USD");

        Payment firstPayment = paymentService.createPayment("key-1", command);
        Payment replayedPayment = paymentService.createPayment("key-1", command);

        assertEquals(firstPayment.getId(), replayedPayment.getId());
        assertEquals(1, paymentRepository.count());
        assertEquals(PaymentStatus.APPROVED, firstPayment.getStatus());
    }

    @Test
    void sameKeyWithDifferentPayloadConflicts() {
        paymentService.createPayment(
                "key-2",
                new CreatePaymentCommand(new BigDecimal("10.00"), "USD"));

        assertThrows(
                IdempotencyConflictException.class,
                () -> paymentService.createPayment(
                        "key-2",
                        new CreatePaymentCommand(new BigDecimal("11.00"), "USD")));
    }

    @Test
    void definitiveDeclineIsNotPending() {
        Payment declinedPayment = paymentService.createPayment(
                "key-3",
                new CreatePaymentCommand(new BigDecimal("10.99"), "USD"));

        assertEquals(PaymentStatus.DECLINED, declinedPayment.getStatus());
    }

    @Test
    void temporaryUnavailabilityStaysPendingForRetry() {
        Payment pendingPayment = paymentService.createPayment(
                "key-4",
                new CreatePaymentCommand(new BigDecimal("10.98"), "USD"));

        assertEquals(PaymentStatus.PENDING, pendingPayment.getStatus());
    }
}

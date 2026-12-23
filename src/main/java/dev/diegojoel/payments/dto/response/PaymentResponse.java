package dev.diegojoel.payments.dto.response;

import dev.diegojoel.payments.model.entity.Payment;

import java.math.BigDecimal;
import java.util.UUID;

public record PaymentResponse(UUID paymentId,
                              BigDecimal amount,
                              String currency,
                              String status) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getId(),
                payment.getAmount(),
                payment.getCurrency(),
                payment.getStatus().name());
    }
}

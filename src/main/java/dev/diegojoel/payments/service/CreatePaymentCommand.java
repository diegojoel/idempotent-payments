package dev.diegojoel.payments.service;

import java.math.BigDecimal;
import java.util.Objects;

/** Input for creating a payment, already validated at the API boundary. */
public record CreatePaymentCommand(BigDecimal amount, String currency) {

    public CreatePaymentCommand {
        Objects.requireNonNull(amount, "amount");
        Objects.requireNonNull(currency, "currency");
    }
}

package dev.diegojoel.payments.gateway;

import java.math.BigDecimal;

/**
 * Port to the external payment provider.
 *
 * <p>The three outcomes are deliberately distinct: a definitive decline is
 * not a failure to retry, and temporary unavailability is not a decline.
 */
public interface PaymentGateway {

    ChargeOutcome charge(BigDecimal amount, String currency);

    enum ChargeOutcome {
        APPROVED,
        DECLINED,
        UNAVAILABLE
    }
}

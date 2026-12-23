package dev.diegojoel.payments.gateway;

import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * Deterministic fake gateway for demos and tests — no real money moves.
 *
 * <ul>
 *   <li>Amounts ending in {@code .99} are definitively declined.</li>
 *   <li>Amounts ending in {@code .98} are temporarily unavailable.</li>
 *   <li>Anything else is approved.</li>
 * </ul>
 */
@Component
public class FakePaymentGateway implements PaymentGateway {

    private static final int DECLINED_CENTS = 99;
    private static final int UNAVAILABLE_CENTS = 98;

    @Override
    public ChargeOutcome charge(BigDecimal amount, String currency) {
        int cents = amount.movePointRight(2).intValueExact() % 100;

        if (cents == DECLINED_CENTS) {
            return ChargeOutcome.DECLINED;
        }
        if (cents == UNAVAILABLE_CENTS) {
            return ChargeOutcome.UNAVAILABLE;
        }
        return ChargeOutcome.APPROVED;
    }
}

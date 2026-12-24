package com.clienttrack.payment.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** The one place where remaining amount, percentage and status are worked out. */
public record PaymentProgress(BigDecimal agreed, BigDecimal received, BigDecimal remaining,
                              BigDecimal percentage, PaymentStatus status) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public static PaymentProgress of(BigDecimal agreed, BigDecimal received) {
        BigDecimal percentage = agreed.signum() == 0
                ? BigDecimal.ZERO.setScale(2)
                // Round down, so 99.999% never shows as 100%.
                : received.multiply(HUNDRED).divide(agreed, 2, RoundingMode.DOWN);

        PaymentStatus status;
        if (received.signum() == 0) {
            status = PaymentStatus.NOT_STARTED;
        } else if (received.compareTo(agreed) < 0) {
            status = PaymentStatus.PARTIALLY_PAID;
        } else {
            status = PaymentStatus.COMPLETED;
        }
        return new PaymentProgress(agreed, received, agreed.subtract(received), percentage, status);
    }
}

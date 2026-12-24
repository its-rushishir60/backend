package com.clienttrack.payment.service;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class PaymentProgressTest {

    private static PaymentProgress progress(String agreed, String received) {
        return PaymentProgress.of(new BigDecimal(agreed), new BigDecimal(received));
    }

    @Test
    void nothingReceivedIsNotStarted() {
        PaymentProgress p = progress("100000.00", "0");
        assertThat(p.status()).isEqualTo(PaymentStatus.NOT_STARTED);
        assertThat(p.remaining()).isEqualByComparingTo("100000");
        assertThat(p.percentage()).isEqualByComparingTo("0");
    }

    @Test
    void partPaymentMatchesTheRequirementExample() {
        PaymentProgress p = progress("100000.00", "60000.00");
        assertThat(p.status()).isEqualTo(PaymentStatus.PARTIALLY_PAID);
        assertThat(p.remaining()).isEqualByComparingTo("40000");
        assertThat(p.percentage()).isEqualByComparingTo("60");
    }

    @Test
    void fullPaymentIsCompleted() {
        PaymentProgress p = progress("50000.00", "50000");
        assertThat(p.status()).isEqualTo(PaymentStatus.COMPLETED);
        assertThat(p.remaining()).isEqualByComparingTo("0");
        assertThat(p.percentage()).isEqualByComparingTo("100");
    }

    @Test
    void onePaisaShortNeverShowsAsComplete() {
        PaymentProgress p = progress("100000.00", "99999.99");
        assertThat(p.status()).isEqualTo(PaymentStatus.PARTIALLY_PAID);
        assertThat(p.percentage()).isEqualByComparingTo("99.99");
    }

    @Test
    void zeroAgreedAmountDoesNotDivideByZero() {
        PaymentProgress p = progress("0", "0");
        assertThat(p.status()).isEqualTo(PaymentStatus.NOT_STARTED);
        assertThat(p.percentage()).isEqualByComparingTo("0");
    }
}

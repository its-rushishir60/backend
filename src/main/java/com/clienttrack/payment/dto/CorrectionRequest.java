package com.clienttrack.payment.dto;

import com.clienttrack.payment.entity.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PastOrPresent;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record CorrectionRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be more than zero")
        @Digits(integer = 13, fraction = 2, message = "Use at most 2 decimal places") BigDecimal amount,
        @NotNull(message = "Payment date is required")
        @PastOrPresent(message = "Date cannot be in the future") LocalDate paymentDate,
        @NotNull(message = "Choose a payment method") PaymentMethod paymentMethod,
        @Size(max = 100) String transactionReference,
        @Size(max = 500) String description,
        @Size(max = 500) String adminRemarks,
        @NotNull Long version,
        @NotBlank(message = "Give a reason for the correction") @Size(max = 500) String reason) {
}

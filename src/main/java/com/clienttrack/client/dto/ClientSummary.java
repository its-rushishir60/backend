package com.clienttrack.client.dto;

import com.clienttrack.payment.service.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClientSummary(BigDecimal agreed, BigDecimal received, BigDecimal remaining, BigDecimal percentage,
                            PaymentStatus status, long entryCount, LocalDate lastPaymentDate) {
}

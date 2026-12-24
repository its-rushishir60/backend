package com.clienttrack.payment.dto;

import com.clienttrack.payment.entity.PaymentAuditLog;

import java.time.LocalDateTime;

public record AuditResponse(Long id, String action, String reason, String previousValues, String updatedValues,
                            String adminName, LocalDateTime createdAt) {

    public static AuditResponse from(PaymentAuditLog a) {
        return new AuditResponse(a.getId(), a.getAction(), a.getReason(), a.getPreviousValues(),
                a.getUpdatedValues(), a.getAdmin().getName(), a.getCreatedAt());
    }
}

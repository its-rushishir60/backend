package com.clienttrack.payment.dto;

import com.clienttrack.attachment.entity.PaymentAttachment;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.entity.RecordStatus;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

public record PaymentResponse(
        Long id, String paymentCode, Long clientId, String clientCode, String clientName, BigDecimal amount,
        LocalDate paymentDate, PaymentMethod paymentMethod, String transactionReference, String description,
        String adminRemarks, RecordStatus status, long version, LocalDateTime createdAt, List<File> attachments) {

    public record File(Long id, String fileName, String fileType, long fileSize, LocalDateTime uploadedAt,
                       LocalDateTime removedAt) {

        public static File from(PaymentAttachment a) {
            return new File(a.getId(), a.getFileName(), a.getFileType(), a.getFileSize(), a.getUploadedAt(),
                    a.getRemovedAt());
        }
    }

    public static PaymentResponse from(Payment p, List<PaymentAttachment> files) {
        return new PaymentResponse(p.getId(), p.getPaymentCode(), p.getClient().getId(),
                p.getClient().getClientCode(), p.getClient().getFullName(), p.getAmount(), p.getPaymentDate(),
                p.getPaymentMethod(), p.getTransactionReference(), p.getDescription(), p.getAdminRemarks(),
                p.getStatus(), p.getVersion(), p.getCreatedAt(), files.stream()
                .map(File::from)
                .toList());
    }
}

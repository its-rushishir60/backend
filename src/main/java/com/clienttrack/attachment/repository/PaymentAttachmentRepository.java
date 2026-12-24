package com.clienttrack.attachment.repository;

import com.clienttrack.attachment.entity.PaymentAttachment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;

public interface PaymentAttachmentRepository
        extends JpaRepository<PaymentAttachment, Long>, JpaSpecificationExecutor<PaymentAttachment> {

    List<PaymentAttachment> findByPaymentIdAndRemovedAtIsNullOrderByUploadedAt(Long paymentId);

    List<PaymentAttachment> findByPaymentIdOrderByUploadedAt(Long paymentId);
}

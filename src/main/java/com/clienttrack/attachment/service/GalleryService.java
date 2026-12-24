package com.clienttrack.attachment.service;

import com.clienttrack.attachment.entity.PaymentAttachment;
import com.clienttrack.attachment.repository.PaymentAttachmentRepository;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.entity.RecordStatus;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

@Service
@Transactional(readOnly = true)
public class GalleryService {

    public record Item(Long id, String fileName, String fileType, Long paymentId, String paymentCode,
                       LocalDate paymentDate, BigDecimal amount, boolean reversed, Long clientId,
                       String clientCode, String clientName) {

        static Item from(PaymentAttachment a) {
            var p = a.getPayment();
            var c = p.getClient();
            return new Item(a.getId(), a.getFileName(), a.getFileType(), p.getId(), p.getPaymentCode(),
                    p.getPaymentDate(), p.getAmount(), p.getStatus() == RecordStatus.REVERSED, c.getId(),
                    c.getClientCode(), c.getFullName());
        }
    }

    private final PaymentAttachmentRepository attachments;

    public GalleryService(PaymentAttachmentRepository attachments) {
        this.attachments = attachments;
    }

    public Page<Item> search(Long clientId, String q, PaymentMethod method, LocalDate from, LocalDate to,
                             int page, int size) {
        Specification<PaymentAttachment> spec = (root, query, cb) -> {
            Path<Object> payment = root.get("payment");
            Path<Object> client = payment.get("client");
            List<Predicate> where = new ArrayList<>();
            where.add(cb.isNull(root.get("removedAt")));
            if (clientId != null) where.add(cb.equal(client.get("id"), clientId));
            if (method != null) where.add(cb.equal(payment.get("paymentMethod"), method));
            if (from != null) where.add(cb.greaterThanOrEqualTo(payment.get("paymentDate"), from));
            if (to != null) where.add(cb.lessThanOrEqualTo(payment.get("paymentDate"), to));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(cb.like(cb.lower(client.get("fullName")), like, '\\'),
                        cb.like(cb.lower(client.get("clientCode")), like, '\\')));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        // Ordered so that a client's files, and a payment's files, sit together.
        Sort order = Sort.by("payment.client.fullName", "payment.client.id")
                .and(Sort.by(Sort.Direction.DESC, "payment.paymentDate", "payment.id"))
                .and(Sort.by("id"));
        return attachments.findAll(spec, PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), order))
                .map(Item::from);
    }
}

package com.clienttrack.payment.service;

import com.clienttrack.activity.entity.ActivityType;
import com.clienttrack.activity.entity.ClientActivityLog;
import com.clienttrack.activity.repository.ClientActivityLogRepository;
import com.clienttrack.attachment.entity.PaymentAttachment;
import com.clienttrack.attachment.repository.PaymentAttachmentRepository;
import com.clienttrack.attachment.service.AttachmentService;
import com.clienttrack.auth.repository.AdminRepository;
import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.common.exception.ApiException;
import com.clienttrack.common.exception.BusinessRuleException;
import com.clienttrack.common.exception.ResourceNotFoundException;
import com.clienttrack.payment.dto.AuditResponse;
import com.clienttrack.payment.dto.CorrectionRequest;
import com.clienttrack.payment.dto.PaymentRequest;
import com.clienttrack.payment.dto.PaymentResponse;
import com.clienttrack.payment.dto.ReversalRequest;
import com.clienttrack.payment.entity.Payment;
import com.clienttrack.payment.entity.PaymentAuditLog;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.entity.RecordStatus;
import com.clienttrack.payment.repository.PaymentAuditLogRepository;
import com.clienttrack.payment.repository.PaymentRepository;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Every change locks the client row first, so two requests cannot both fit under the agreed amount.
 * READ_COMMITTED makes the totals read after the lock see what the previous holder committed.
 */
@Service
@Transactional(isolation = Isolation.READ_COMMITTED)
public class PaymentService {

    private final PaymentRepository payments;
    private final PaymentAuditLogRepository audits;
    private final PaymentAttachmentRepository files;
    private final AttachmentService attachments;
    private final ClientRepository clients;
    private final ClientActivityLogRepository activity;
    private final AdminRepository admins;
    private final ObjectMapper json;

    public PaymentService(PaymentRepository payments, PaymentAuditLogRepository audits,
                          PaymentAttachmentRepository files, AttachmentService attachments,
                          ClientRepository clients, ClientActivityLogRepository activity,
                          AdminRepository admins, ObjectMapper json) {
        this.payments = payments;
        this.audits = audits;
        this.files = files;
        this.attachments = attachments;
        this.clients = clients;
        this.activity = activity;
        this.admins = admins;
        this.json = json;
    }

    public PaymentResponse create(PaymentRequest r, List<MultipartFile> uploads, String key, Long adminId) {
        if (key.isBlank() || key.length() > 64) {
            throw new BusinessRuleException("BAD_IDEMPOTENCY_KEY", "Idempotency-Key must be 1 to 64 characters");
        }
        Client client = lock(r.clientId());

        // A repeated submission returns the payment already saved instead of recording it twice.
        Payment existing = payments.findByIdempotencyKey(key).orElse(null);
        if (existing != null) {
            if (!existing.getClient().getId().equals(client.getId())
                    || existing.getAmount().compareTo(r.amount()) != 0
                    || !existing.getPaymentDate().equals(r.paymentDate())
                    || existing.getPaymentMethod() != r.paymentMethod()) {
                throw new ApiException(HttpStatus.CONFLICT, "ALREADY_SUBMITTED",
                        "This form was already saved as " + existing.getPaymentCode()
                                + ". Check the payment history before entering it again.");
            }
            return respond(existing);
        }

        if (client.isArchived()) {
            throw new BusinessRuleException("CLIENT_ARCHIVED", "Restore this client before adding a payment");
        }
        BigDecimal received = payments.sumValidAmount(client.getId());
        requireWithinAgreed(client, received.add(r.amount()), client.getAgreedAmount().subtract(received));
        List<AttachmentService.Proof> proofs = attachments.validate(uploads);

        Payment payment = new Payment();
        payment.setClient(client);
        payment.setIdempotencyKey(key);
        apply(payment, r.amount(), r.paymentDate(), r.paymentMethod(), r.transactionReference(), r.description(),
                r.adminRemarks());
        payments.saveAndFlush(payment);
        payment.assignCode();
        attachments.store(payment, proofs);

        audit(payment, adminId, "CREATED", null, null, snapshot(payment));
        log(client, ActivityType.PAYMENT_ADDED,
                "Payment " + payment.getPaymentCode() + " of " + payment.getAmount().toPlainString() + " added");
        log(client, ActivityType.PROOF_UPLOADED,
                proofs.size() + " proof file(s) uploaded for " + payment.getPaymentCode());
        logCompletion(client, received, received.add(r.amount()));
        payments.flush();
        return respond(payment);
    }

    public PaymentResponse correct(Long id, CorrectionRequest r, Long adminId) {
        Client client = lock(clientIdOf(id));
        Payment payment = editable(id, r.version());
        BigDecimal received = payments.sumValidAmount(client.getId());
        BigDecimal others = received.subtract(payment.getAmount());
        requireWithinAgreed(client, others.add(r.amount()), client.getAgreedAmount().subtract(others));

        String before = snapshot(payment);
        apply(payment, r.amount(), r.paymentDate(), r.paymentMethod(), r.transactionReference(), r.description(),
                r.adminRemarks());
        String after = snapshot(payment);
        if (before.equals(after)) {
            throw new BusinessRuleException("NOTHING_CHANGED", "Nothing was changed");
        }
        audit(payment, adminId, "CORRECTED", r.reason().trim(), before, after);
        log(client, ActivityType.PAYMENT_CORRECTED, "Payment " + payment.getPaymentCode() + " corrected");
        logCompletion(client, received, others.add(r.amount()));
        payments.flush();
        return respond(payment);
    }

    public PaymentResponse reverse(Long id, ReversalRequest r, Long adminId) {
        Client client = lock(clientIdOf(id));
        Payment payment = editable(id, r.version());
        String before = snapshot(payment);
        payment.setStatus(RecordStatus.REVERSED);
        audit(payment, adminId, "REVERSED", r.reason().trim(), before, snapshot(payment));
        log(client, ActivityType.PAYMENT_REVERSED, "Payment " + payment.getPaymentCode() + " reversed");
        payments.flush();
        return respond(payment);
    }

    @Transactional(readOnly = true)
    public PaymentResponse get(Long id) {
        return respond(find(id));
    }

    @Transactional(readOnly = true)
    public List<AuditResponse> history(Long id) {
        find(id);
        return audits.findByPaymentIdOrderByCreatedAtDesc(id).stream().map(AuditResponse::from).toList();
    }

    @Transactional(readOnly = true)
    public Page<PaymentResponse> list(Long clientId, String q, PaymentMethod method, LocalDate from, LocalDate to,
                                      int page, int size) {
        Specification<Payment> spec = (root, query, cb) -> {
            List<Predicate> where = new ArrayList<>();
            if (clientId != null) where.add(cb.equal(root.get("client").get("id"), clientId));
            if (method != null) where.add(cb.equal(root.get("paymentMethod"), method));
            if (from != null) where.add(cb.greaterThanOrEqualTo(root.get("paymentDate"), from));
            if (to != null) where.add(cb.lessThanOrEqualTo(root.get("paymentDate"), to));
            if (q != null && !q.isBlank()) {
                String like = "%" + q.trim().toLowerCase(Locale.ROOT)
                        .replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_") + "%";
                where.add(cb.or(Stream.of(root.<String>get("paymentCode"), root.<String>get("transactionReference"),
                                root.get("client").<String>get("fullName"),
                                root.get("client").<String>get("clientCode"))
                        .map(field -> cb.like(cb.lower(field), like, '\\'))
                        .toArray(Predicate[]::new)));
            }
            return cb.and(where.toArray(Predicate[]::new));
        };
        Sort newest = Sort.by(Sort.Direction.DESC, "paymentDate", "id");
        return payments.findAll(spec, PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, 100), newest))
                .map(this::respond);
    }

    public PaymentResponse addFiles(Long id, List<MultipartFile> uploads, Long replaces, String reason, Long adminId) {
        Client client = lock(clientIdOf(id));
        Payment payment = changeable(id);
        List<AttachmentService.Proof> proofs = attachments.validate(uploads);
        List<PaymentAttachment> current = files.findByPaymentIdAndRemovedAtIsNullOrderByUploadedAt(id);
        String before = names(current);
        PaymentAttachment old = null;
        if (replaces != null) {
            old = owned(current, replaces);
            if (proofs.size() != 1) {
                throw new BusinessRuleException("ONE_REPLACEMENT", "Choose exactly one replacement file");
            }
            requireReason(reason);
        }
        if (current.size() + proofs.size() - (old == null ? 0 : 1) > AttachmentService.MAX_FILES) {
            throw new BusinessRuleException("TOO_MANY_FILES",
                    "A payment can have at most " + AttachmentService.MAX_FILES + " files");
        }
        if (old != null) old.markRemoved();
        attachments.store(payment, proofs);
        List<PaymentAttachment> now = files.findByPaymentIdAndRemovedAtIsNullOrderByUploadedAt(id);
        audit(payment, adminId, old == null ? "ATTACHMENT_ADDED" : "ATTACHMENT_REPLACED",
                old == null ? null : reason.trim(), before, names(now));
        log(client, ActivityType.PROOF_UPLOADED,
                (old == null ? "Proof added to " : "Proof replaced on ") + payment.getPaymentCode());
        return respond(payment);
    }

    public void removeFile(Long attachmentId, String reason, Long adminId) {
        PaymentAttachment found = files.findById(attachmentId)
                .orElseThrow(() -> new ResourceNotFoundException("Attachment", attachmentId));
        Long id = found.getPayment().getId();
        Client client = lock(clientIdOf(id));
        Payment payment = changeable(id);
        requireReason(reason);
        List<PaymentAttachment> current = files.findByPaymentIdAndRemovedAtIsNullOrderByUploadedAt(id);
        PaymentAttachment target = owned(current, attachmentId);
        if (current.size() == 1) {
            throw new BusinessRuleException("PROOF_REQUIRED",
                    "A payment needs at least one proof. Replace this file instead.");
        }
        String before = names(current);
        target.markRemoved();
        audit(payment, adminId, "ATTACHMENT_REMOVED", reason.trim(), before,
                names(current.stream().filter(a -> a != target).toList()));
        log(client, ActivityType.PROOF_REMOVED, "Proof removed from " + payment.getPaymentCode());
    }

    /** Every file the payment has had, including removed and replaced ones. */
    @Transactional(readOnly = true)
    public List<PaymentResponse.File> allFiles(Long id) {
        find(id);
        return files.findByPaymentIdOrderByUploadedAt(id).stream().map(PaymentResponse.File::from).toList();
    }

    private Payment changeable(Long id) {
        Payment payment = find(id);
        if (payment.getStatus() == RecordStatus.REVERSED) {
            throw new BusinessRuleException("ALREADY_REVERSED", "A reversed payment cannot be changed");
        }
        return payment;
    }

    private static PaymentAttachment owned(List<PaymentAttachment> current, Long attachmentId) {
        return current.stream().filter(a -> a.getId().equals(attachmentId)).findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Attachment", attachmentId));
    }

    private static void requireReason(String reason) {
        if (reason == null || reason.isBlank() || reason.length() > 500) {
            throw new BusinessRuleException("REASON_REQUIRED", "Give a reason of up to 500 characters");
        }
    }

    private String names(List<PaymentAttachment> list) {
        return json.writeValueAsString(Map.of("files",
                list.stream().map(PaymentAttachment::getFileName).collect(Collectors.joining(", "))));
    }

    private Client lock(Long clientId) {
        return clients.findByIdForUpdate(clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Client", clientId));
    }

    private Long clientIdOf(Long paymentId) {
        return find(paymentId).getClient().getId();
    }

    private Payment find(Long id) {
        return payments.findById(id).orElseThrow(() -> new ResourceNotFoundException("Payment", id));
    }

    private Payment editable(Long id, long version) {
        Payment payment = find(id);
        if (payment.getStatus() == RecordStatus.REVERSED) {
            throw new BusinessRuleException("ALREADY_REVERSED", "A reversed payment cannot be changed");
        }
        if (payment.getVersion() != version) {
            throw new ApiException(HttpStatus.CONFLICT, "STALE_DATA",
                    "This record changed since you opened it. Reload and try again.");
        }
        return payment;
    }

    private static void requireWithinAgreed(Client client, BigDecimal newTotal, BigDecimal allowed) {
        if (newTotal.compareTo(client.getAgreedAmount()) > 0) {
            throw new BusinessRuleException("OVERPAYMENT",
                    "Amount is more than the remaining " + allowed.toPlainString());
        }
    }

    private static void apply(Payment p, BigDecimal amount, LocalDate date, PaymentMethod method, String reference,
                              String description, String remarks) {
        p.setAmount(amount.setScale(2));
        p.setPaymentDate(date);
        p.setPaymentMethod(method);
        p.setTransactionReference(clean(reference));
        p.setDescription(clean(description));
        p.setAdminRemarks(clean(remarks));
    }

    private static String clean(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    private String snapshot(Payment p) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("amount", p.getAmount().toPlainString());
        values.put("paymentDate", p.getPaymentDate().toString());
        values.put("paymentMethod", p.getPaymentMethod().name());
        values.put("transactionReference", p.getTransactionReference());
        values.put("description", p.getDescription());
        values.put("adminRemarks", p.getAdminRemarks());
        values.put("status", p.getStatus().name());
        return json.writeValueAsString(values);
    }

    private void audit(Payment payment, Long adminId, String action, String reason, String before, String after) {
        audits.save(new PaymentAuditLog(payment, admins.getReferenceById(adminId), action, reason, before, after));
    }

    private void log(Client client, ActivityType type, String description) {
        activity.save(new ClientActivityLog(client, type, description));
    }

    private void logCompletion(Client client, BigDecimal before, BigDecimal after) {
        if (before.compareTo(client.getAgreedAmount()) < 0 && after.compareTo(client.getAgreedAmount()) >= 0) {
            log(client, ActivityType.PAYMENT_COMPLETED, "Payment completed");
        }
    }

    private PaymentResponse respond(Payment payment) {
        return PaymentResponse.from(payment, files.findByPaymentIdAndRemovedAtIsNullOrderByUploadedAt(payment.getId()));
    }
}

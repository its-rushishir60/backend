package com.clienttrack.attachment.entity;

import com.clienttrack.payment.entity.Payment;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "payment_attachments")
public class PaymentAttachment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false, updatable = false)
    private Payment payment;

    /** Name the admin uploaded; for display only. */
    @Column(nullable = false)
    private String fileName;

    /** Server-generated key relative to the upload root. */
    @Column(nullable = false, unique = true)
    private String filePath;

    @Column(nullable = false, length = 100)
    private String fileType;

    @Column(nullable = false)
    private long fileSize;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime uploadedAt;

    /** Set instead of deleting, so the history survives. */
    private LocalDateTime removedAt;

    protected PaymentAttachment() {
    }

    public PaymentAttachment(Payment payment, String fileName, String filePath, String fileType, long fileSize) {
        this.payment = payment;
        this.fileName = fileName;
        this.filePath = filePath;
        this.fileType = fileType;
        this.fileSize = fileSize;
    }

    public Long getId() { return id; }
    public Payment getPayment() { return payment; }
    public String getFileName() { return fileName; }
    public String getFilePath() { return filePath; }
    public String getFileType() { return fileType; }
    public long getFileSize() { return fileSize; }
    public LocalDateTime getUploadedAt() { return uploadedAt; }
    public LocalDateTime getRemovedAt() { return removedAt; }
    public void markRemoved() { this.removedAt = LocalDateTime.now(); }
}

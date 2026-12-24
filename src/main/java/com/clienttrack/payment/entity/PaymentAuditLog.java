package com.clienttrack.payment.entity;

import com.clienttrack.auth.entity.Admin;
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
import org.hibernate.annotations.Immutable;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/** Append-only history of financial changes. */
@Entity
@Immutable
@Table(name = "payment_audit_logs")
public class PaymentAuditLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "payment_id", nullable = false)
    private Payment payment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admin_id", nullable = false)
    private Admin admin;

    @Column(nullable = false, length = 30)
    private String action;

    @Column(length = 500)
    private String reason;

    @JdbcTypeCode(SqlTypes.JSON)
    private String previousValues;

    @JdbcTypeCode(SqlTypes.JSON)
    private String updatedValues;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private LocalDateTime createdAt;

    protected PaymentAuditLog() {
    }

    public PaymentAuditLog(Payment payment, Admin admin, String action, String reason,
                           String previousValues, String updatedValues) {
        this.payment = payment;
        this.admin = admin;
        this.action = action;
        this.reason = reason;
        this.previousValues = previousValues;
        this.updatedValues = updatedValues;
    }

    public Long getId() { return id; }
    public Payment getPayment() { return payment; }
    public Admin getAdmin() { return admin; }
    public String getAction() { return action; }
    public String getReason() { return reason; }
    public String getPreviousValues() { return previousValues; }
    public String getUpdatedValues() { return updatedValues; }
    public LocalDateTime getCreatedAt() { return createdAt; }
}

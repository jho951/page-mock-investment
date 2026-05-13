package com.paymentservice.app.domain.payment.entity;

import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.Version;
import java.time.Instant;

@Entity
@Table(name = "payments")
public class PaymentEntity {

    @Id
    @Column(nullable = false, length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String merchantId;

    @Column(nullable = false, length = 64)
    private String orderId;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Column(nullable = false, length = 255)
    private String paymentMethodToken;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private PaymentStatus status;

    private Instant approvedAt;

    private Instant capturedAt;

    private Instant canceledAt;

    private Instant refundedAt;

    @Column(length = 64)
    private String failureCode;

    @Column(length = 500)
    private String failureReason;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    @Version
    private long version;

    protected PaymentEntity() {
    }

    public PaymentEntity(
        String id,
        String merchantId,
        String orderId,
        long amount,
        String currency,
        String paymentMethodToken,
        PaymentStatus status
    ) {
        this.id = id;
        this.merchantId = merchantId;
        this.orderId = orderId;
        this.amount = amount;
        this.currency = currency;
        this.paymentMethodToken = paymentMethodToken;
        this.status = status;
    }

    @PrePersist
    void prePersist() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
    }

    @PreUpdate
    void preUpdate() {
        this.updatedAt = Instant.now();
    }

    public void transitionTo(PaymentStatus nextStatus, Instant occurredAt) {
        this.status = nextStatus;
        if (nextStatus == PaymentStatus.AUTHORIZED) {
            this.approvedAt = occurredAt;
            this.failureCode = null;
            this.failureReason = null;
        } else if (nextStatus == PaymentStatus.CAPTURED) {
            this.capturedAt = occurredAt;
        } else if (nextStatus == PaymentStatus.CANCELED) {
            this.canceledAt = occurredAt;
        } else if (nextStatus == PaymentStatus.REFUNDED) {
            this.refundedAt = occurredAt;
        }
    }

    public void fail(String code, String reason, Instant occurredAt) {
        this.status = PaymentStatus.FAILED;
        this.failureCode = code;
        this.failureReason = reason;
        this.updatedAt = occurredAt;
    }

    public String getId() {
        return id;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public String getOrderId() {
        return orderId;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public String getPaymentMethodToken() {
        return paymentMethodToken;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public Instant getApprovedAt() {
        return approvedAt;
    }

    public Instant getCapturedAt() {
        return capturedAt;
    }

    public Instant getCanceledAt() {
        return canceledAt;
    }

    public Instant getRefundedAt() {
        return refundedAt;
    }

    public String getFailureCode() {
        return failureCode;
    }

    public String getFailureReason() {
        return failureReason;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

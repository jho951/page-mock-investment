package com.paymentservice.app.domain.settlement.entity;

import com.paymentservice.app.domain.settlement.constant.SettlementStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(
    name = "settlements",
    uniqueConstraints = @UniqueConstraint(name = "uk_settlement_merchant_date", columnNames = {"merchantId", "settlementDate"})
)
public class SettlementEntity {

    @Id
    @Column(nullable = false, length = 64)
    private String id;

    @Column(nullable = false, length = 64)
    private String merchantId;

    @Column(nullable = false)
    private LocalDate settlementDate;

    @Column(nullable = false)
    private long grossAmount;

    @Column(nullable = false)
    private long feeAmount;

    @Column(nullable = false)
    private long refundAmount;

    @Column(nullable = false)
    private long holdAmount;

    @Column(nullable = false)
    private long netAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private SettlementStatus status;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    protected SettlementEntity() {
    }

    public SettlementEntity(
        String id,
        String merchantId,
        LocalDate settlementDate,
        long grossAmount,
        long feeAmount,
        long refundAmount,
        long holdAmount,
        long netAmount,
        SettlementStatus status
    ) {
        this.id = id;
        this.merchantId = merchantId;
        this.settlementDate = settlementDate;
        this.grossAmount = grossAmount;
        this.feeAmount = feeAmount;
        this.refundAmount = refundAmount;
        this.holdAmount = holdAmount;
        this.netAmount = netAmount;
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

    public String getId() {
        return id;
    }

    public String getMerchantId() {
        return merchantId;
    }

    public LocalDate getSettlementDate() {
        return settlementDate;
    }

    public long getGrossAmount() {
        return grossAmount;
    }

    public long getFeeAmount() {
        return feeAmount;
    }

    public long getRefundAmount() {
        return refundAmount;
    }

    public long getHoldAmount() {
        return holdAmount;
    }

    public long getNetAmount() {
        return netAmount;
    }

    public SettlementStatus getStatus() {
        return status;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getUpdatedAt() {
        return updatedAt;
    }
}

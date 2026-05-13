package com.paymentservice.app.domain.reconciliation.entity;

import com.paymentservice.app.domain.reconciliation.constant.ReconciliationResultType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "reconciliation_results")
public class ReconciliationResultEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private Long fileId;

    @Column(length = 128)
    private String externalTransactionId;

    @Column(length = 64)
    private String internalPaymentId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private ReconciliationResultType resultType;

    private Long externalAmount;

    private Long internalAmount;

    @Column(length = 32)
    private String externalStatus;

    @Column(length = 32)
    private String internalStatus;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected ReconciliationResultEntity() {
    }

    public ReconciliationResultEntity(
        Long fileId,
        String externalTransactionId,
        String internalPaymentId,
        ReconciliationResultType resultType,
        Long externalAmount,
        Long internalAmount,
        String externalStatus,
        String internalStatus
    ) {
        this.fileId = fileId;
        this.externalTransactionId = externalTransactionId;
        this.internalPaymentId = internalPaymentId;
        this.resultType = resultType;
        this.externalAmount = externalAmount;
        this.internalAmount = internalAmount;
        this.externalStatus = externalStatus;
        this.internalStatus = internalStatus;
    }

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public Long getFileId() {
        return fileId;
    }

    public String getExternalTransactionId() {
        return externalTransactionId;
    }

    public String getInternalPaymentId() {
        return internalPaymentId;
    }

    public ReconciliationResultType getResultType() {
        return resultType;
    }

    public Long getExternalAmount() {
        return externalAmount;
    }

    public Long getInternalAmount() {
        return internalAmount;
    }

    public String getExternalStatus() {
        return externalStatus;
    }

    public String getInternalStatus() {
        return internalStatus;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

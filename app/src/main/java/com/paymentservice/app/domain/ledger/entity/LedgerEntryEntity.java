package com.paymentservice.app.domain.ledger.entity;

import com.paymentservice.app.domain.ledger.constant.LedgerDirection;
import com.paymentservice.app.domain.ledger.constant.LedgerReason;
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
@Table(name = "ledger_entries")
public class LedgerEntryEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String transactionId;

    @Column(nullable = false, length = 64)
    private String entryGroupId;

    @Column(nullable = false, length = 64)
    private String accountId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private LedgerDirection direction;

    @Column(nullable = false)
    private long amount;

    @Column(nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 32)
    private LedgerReason reason;

    @Column(nullable = false, length = 32)
    private String referenceType;

    @Column(nullable = false, length = 64)
    private String referenceId;

    private Long reversalOfEntryId;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected LedgerEntryEntity() {
    }

    public LedgerEntryEntity(
        String transactionId,
        String entryGroupId,
        String accountId,
        LedgerDirection direction,
        long amount,
        String currency,
        LedgerReason reason,
        String referenceType,
        String referenceId,
        Long reversalOfEntryId
    ) {
        this.transactionId = transactionId;
        this.entryGroupId = entryGroupId;
        this.accountId = accountId;
        this.direction = direction;
        this.amount = amount;
        this.currency = currency;
        this.reason = reason;
        this.referenceType = referenceType;
        this.referenceId = referenceId;
        this.reversalOfEntryId = reversalOfEntryId;
    }

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getTransactionId() {
        return transactionId;
    }

    public String getEntryGroupId() {
        return entryGroupId;
    }

    public String getAccountId() {
        return accountId;
    }

    public LedgerDirection getDirection() {
        return direction;
    }

    public long getAmount() {
        return amount;
    }

    public String getCurrency() {
        return currency;
    }

    public LedgerReason getReason() {
        return reason;
    }

    public String getReferenceType() {
        return referenceType;
    }

    public String getReferenceId() {
        return referenceId;
    }

    public Long getReversalOfEntryId() {
        return reversalOfEntryId;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

package com.paymentservice.app.domain.settlement.entity;

import com.paymentservice.app.domain.settlement.constant.SettlementItemType;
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
@Table(name = "settlement_items")
public class SettlementItemEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String settlementId;

    @Column(length = 64)
    private String paymentId;

    @Column(nullable = false)
    private long amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private SettlementItemType itemType;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected SettlementItemEntity() {
    }

    public SettlementItemEntity(String settlementId, String paymentId, long amount, SettlementItemType itemType) {
        this.settlementId = settlementId;
        this.paymentId = paymentId;
        this.amount = amount;
        this.itemType = itemType;
    }

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }
}

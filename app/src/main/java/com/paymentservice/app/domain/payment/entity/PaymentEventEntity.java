package com.paymentservice.app.domain.payment.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Lob;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "payment_events")
public class PaymentEventEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 64)
    private String paymentId;

    @Column(nullable = false, length = 64)
    private String eventType;

    @Column(length = 32)
    private String fromStatus;

    @Column(length = 32)
    private String toStatus;

    @Lob
    private String payload;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected PaymentEventEntity() {
    }

    public PaymentEventEntity(
        String paymentId,
        String eventType,
        String fromStatus,
        String toStatus,
        String payload
    ) {
        this.paymentId = paymentId;
        this.eventType = eventType;
        this.fromStatus = fromStatus;
        this.toStatus = toStatus;
        this.payload = payload;
    }

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }
}

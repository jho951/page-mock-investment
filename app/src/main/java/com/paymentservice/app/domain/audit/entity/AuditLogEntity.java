package com.paymentservice.app.domain.audit.entity;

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
@Table(name = "audit_logs")
public class AuditLogEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 32)
    private String actorType;

    @Column(nullable = false, length = 128)
    private String actorId;

    @Column(nullable = false, length = 80)
    private String action;

    @Column(nullable = false, length = 64)
    private String targetType;

    @Column(nullable = false, length = 128)
    private String targetId;

    @Column(nullable = false, length = 32)
    private String decision;

    @Column(length = 500)
    private String reason;

    @Column(length = 128)
    private String requestId;

    @Column(length = 128)
    private String correlationId;

    @Lob
    private String metadata;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    protected AuditLogEntity() {
    }

    public AuditLogEntity(
        String actorType,
        String actorId,
        String action,
        String targetType,
        String targetId,
        String decision,
        String reason,
        String requestId,
        String correlationId,
        String metadata
    ) {
        this.actorType = actorType;
        this.actorId = actorId;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.decision = decision;
        this.reason = reason;
        this.requestId = requestId;
        this.correlationId = correlationId;
        this.metadata = metadata;
    }

    @PrePersist
    void prePersist() {
        this.createdAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getActorType() {
        return actorType;
    }

    public String getActorId() {
        return actorId;
    }

    public String getAction() {
        return action;
    }

    public String getTargetType() {
        return targetType;
    }

    public String getTargetId() {
        return targetId;
    }

    public String getDecision() {
        return decision;
    }

    public String getReason() {
        return reason;
    }

    public String getRequestId() {
        return requestId;
    }

    public String getCorrelationId() {
        return correlationId;
    }

    public String getMetadata() {
        return metadata;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}

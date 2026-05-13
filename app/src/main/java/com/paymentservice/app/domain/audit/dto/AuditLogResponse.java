package com.paymentservice.app.domain.audit.dto;

import java.time.Instant;

public record AuditLogResponse(
    Long id,
    String actorType,
    String actorId,
    String action,
    String targetType,
    String targetId,
    String decision,
    String reason,
    String requestId,
    String correlationId,
    String metadata,
    Instant createdAt
) {
}

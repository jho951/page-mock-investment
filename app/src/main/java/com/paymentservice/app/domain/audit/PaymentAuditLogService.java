package com.paymentservice.app.domain.audit;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentservice.app.domain.audit.dto.AuditLogResponse;
import com.paymentservice.app.domain.audit.entity.AuditLogEntity;
import com.paymentservice.app.domain.audit.repository.AuditLogRepository;
import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import com.paymentservice.app.domain.payment.entity.PaymentEntity;
import com.paymentservice.common.web.ContractHeaders;
import io.github.jho951.platform.governance.api.AuditEntry;
import io.github.jho951.platform.governance.api.GovernanceAuditRecorder;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class PaymentAuditLogService {

    private final GovernanceAuditRecorder governanceAuditRecorder;
    private final AuditLogRepository auditLogRepository;
    private final ObjectMapper objectMapper;

    public PaymentAuditLogService(
        GovernanceAuditRecorder governanceAuditRecorder,
        AuditLogRepository auditLogRepository,
        ObjectMapper objectMapper
    ) {
        this.governanceAuditRecorder = governanceAuditRecorder;
        this.auditLogRepository = auditLogRepository;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public void recordPaymentCreated(PaymentEntity payment) {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("orderId", payment.getOrderId());
        metadata.put("amount", Long.toString(payment.getAmount()));
        metadata.put("currency", payment.getCurrency());
        metadata.put("status", payment.getStatus().name());
        record("payment", "PAYMENT_CREATED", "MERCHANT", payment.getMerchantId(), "PAYMENT", payment.getId(), "SUCCESS",
            "payment created", metadata);
    }

    @Transactional
    public void recordPaymentStatusChanged(PaymentEntity payment, PaymentStatus from, PaymentStatus to, String reason) {
        Map<String, String> metadata = new LinkedHashMap<>();
        metadata.put("merchantId", payment.getMerchantId());
        metadata.put("fromStatus", from == null ? "" : from.name());
        metadata.put("toStatus", to.name());
        record("payment", "PAYMENT_STATUS_CHANGED", "MERCHANT", payment.getMerchantId(), "PAYMENT", payment.getId(),
            "SUCCESS", reason, metadata);
    }

    @Transactional
    public void recordAdminQuery(String action, String targetType, String targetId, Map<String, String> metadata) {
        record("admin", action, "ADMIN", resolveUserId(), targetType, targetId, "SUCCESS", "admin query", metadata);
    }

    @Transactional
    public void recordSettlementAction(
        String action,
        String actorId,
        String targetId,
        String decision,
        String reason,
        Map<String, String> metadata
    ) {
        record("settlement", action, "SYSTEM", actorId, "SETTLEMENT", targetId, decision, reason, metadata);
    }

    @Transactional
    public void recordReconciliationAction(
        String action,
        String targetId,
        String decision,
        String reason,
        Map<String, String> metadata
    ) {
        record("reconciliation", action, "ADMIN", resolveUserId(), "RECONCILIATION_FILE", targetId, decision, reason, metadata);
    }

    @Transactional(readOnly = true)
    public List<AuditLogResponse> getAuditLogs(String targetType, String targetId) {
        String normalizedType = normalizeFilter(targetType);
        String normalizedId = normalizeFilter(targetId);
        return auditLogRepository.findByFilters(normalizedType, normalizedId).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public void record(
        String category,
        String action,
        String actorType,
        String actorId,
        String targetType,
        String targetId,
        String decision,
        String reason,
        Map<String, String> metadata
    ) {
        Instant occurredAt = Instant.now();
        Map<String, String> attributes = new LinkedHashMap<>();
        attributes.put("eventType", action);
        attributes.put("actorType", normalizeText(actorType, "SYSTEM"));
        attributes.put("actorId", normalizeText(actorId, "system"));
        attributes.put("targetType", normalizeText(targetType, "UNKNOWN"));
        attributes.put("targetId", normalizeText(targetId, "UNKNOWN"));
        attributes.put("decision", normalizeText(decision, "SUCCESS"));
        attributes.put("reason", reason == null ? "" : reason);
        attributes.put("requestId", resolveHeader(ContractHeaders.REQUEST_ID));
        attributes.put("correlationId", resolveHeader(ContractHeaders.CORRELATION_ID));
        attributes.put("occurredAt", occurredAt.toString());
        if (metadata != null) {
            metadata.forEach((key, value) -> attributes.put("meta." + key, value == null ? "" : value));
        }

        governanceAuditRecorder.record(new AuditEntry(category, action, attributes, occurredAt));
        auditLogRepository.save(new AuditLogEntity(
            normalizeText(actorType, "SYSTEM"),
            normalizeText(actorId, "system"),
            action,
            normalizeText(targetType, "UNKNOWN"),
            normalizeText(targetId, "UNKNOWN"),
            normalizeText(decision, "SUCCESS"),
            reason,
            resolveHeader(ContractHeaders.REQUEST_ID),
            resolveHeader(ContractHeaders.CORRELATION_ID),
            serializeMetadata(metadata)
        ));
    }

    private AuditLogResponse toResponse(AuditLogEntity entity) {
        return new AuditLogResponse(
            entity.getId(),
            entity.getActorType(),
            entity.getActorId(),
            entity.getAction(),
            entity.getTargetType(),
            entity.getTargetId(),
            entity.getDecision(),
            entity.getReason(),
            entity.getRequestId(),
            entity.getCorrelationId(),
            entity.getMetadata(),
            entity.getCreatedAt()
        );
    }

    private String serializeMetadata(Map<String, String> metadata) {
        try {
            return objectMapper.writeValueAsString(metadata == null ? Map.of() : metadata);
        } catch (JsonProcessingException exception) {
            return "{}";
        }
    }

    private String resolveUserId() {
        String userId = resolveHeader(ContractHeaders.USER_ID);
        return userId == null || userId.isBlank() ? "system" : userId;
    }

    private String resolveHeader(String headerName) {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return "";
        }
        HttpServletRequest request = attributes.getRequest();
        String value = request.getHeader(headerName);
        return value == null ? "" : value;
    }

    private String normalizeText(String value, String defaultValue) {
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        return value;
    }

    private String normalizeFilter(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

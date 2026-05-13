package com.paymentservice.app.domain.payment.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentservice.app.domain.audit.PaymentAuditLogService;
import com.paymentservice.app.domain.ledger.service.LedgerService;
import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import com.paymentservice.app.domain.payment.dto.PaymentCreateRequest;
import com.paymentservice.app.domain.payment.dto.PaymentListResponse;
import com.paymentservice.app.domain.payment.dto.PaymentResponse;
import com.paymentservice.app.domain.payment.entity.IdempotencyKeyEntity;
import com.paymentservice.app.domain.payment.entity.PaymentEntity;
import com.paymentservice.app.domain.payment.entity.PaymentEventEntity;
import com.paymentservice.app.domain.payment.repository.IdempotencyKeyRepository;
import com.paymentservice.app.domain.payment.repository.PaymentEventRepository;
import com.paymentservice.app.domain.payment.repository.PaymentRepository;
import com.paymentservice.common.base.constant.ErrorCode;
import com.paymentservice.common.base.constant.SuccessCode;
import com.paymentservice.common.base.exception.BusinessException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PaymentService {

    private final PaymentRepository paymentRepository;
    private final PaymentEventRepository paymentEventRepository;
    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final PaymentAuditLogService paymentAuditLogService;
    private final LedgerService ledgerService;
    private final ObjectMapper objectMapper;

    public PaymentService(
        PaymentRepository paymentRepository,
        PaymentEventRepository paymentEventRepository,
        IdempotencyKeyRepository idempotencyKeyRepository,
        PaymentAuditLogService paymentAuditLogService,
        LedgerService ledgerService,
        ObjectMapper objectMapper
    ) {
        this.paymentRepository = paymentRepository;
        this.paymentEventRepository = paymentEventRepository;
        this.idempotencyKeyRepository = idempotencyKeyRepository;
        this.paymentAuditLogService = paymentAuditLogService;
        this.ledgerService = ledgerService;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public PaymentResponse createPayment(String idempotencyKey, PaymentCreateRequest request) {
        String normalizedKey = normalizeIdempotencyKey(idempotencyKey);
        validateAmount(request.amount());
        String requestHash = requestHash(request);

        IdempotencyKeyEntity existing = idempotencyKeyRepository.findById(normalizedKey).orElse(null);
        if (existing != null) {
            return replayOrThrow(existing, requestHash);
        }

        try {
            PaymentEntity payment = new PaymentEntity(
                nextPaymentId(),
                request.merchantId().trim(),
                request.orderId().trim(),
                request.amount(),
                request.currency().trim().toUpperCase(),
                request.paymentMethodToken().trim(),
                PaymentStatus.READY
            );
            paymentRepository.save(payment);
            recordEvent(payment, "CREATED", null, PaymentStatus.READY, "payment created");
            transition(payment, PaymentStatus.AUTHORIZING, "authorization started");
            transition(payment, PaymentStatus.AUTHORIZED, "authorization approved");

            PaymentResponse response = toResponse(payment);
            IdempotencyKeyEntity snapshot = new IdempotencyKeyEntity(
                normalizedKey,
                requestHash,
                payment.getId(),
                SuccessCode.PAYMENT_CREATE_SUCCESS.getHttpStatus(),
                SuccessCode.PAYMENT_CREATE_SUCCESS.getCode(),
                SuccessCode.PAYMENT_CREATE_SUCCESS.getMessage(),
                serialize(response)
            );
            idempotencyKeyRepository.save(snapshot);
            paymentAuditLogService.recordPaymentCreated(payment);
            return response;
        } catch (DataIntegrityViolationException exception) {
            IdempotencyKeyEntity duplicate = idempotencyKeyRepository.findById(normalizedKey)
                .orElseThrow(() -> exception);
            return replayOrThrow(duplicate, requestHash);
        }
    }

    @Transactional(readOnly = true)
    public PaymentResponse getPayment(String paymentId) {
        return toResponse(findPayment(paymentId));
    }

    @Transactional(readOnly = true)
    public PaymentListResponse listPayments(String merchantId, String orderId, PaymentStatus status) {
        List<PaymentResponse> items = paymentRepository.findByFilters(
            normalizeFilter(merchantId),
            normalizeFilter(orderId),
            status
        ).stream().map(this::toResponse).toList();
        return new PaymentListResponse(items, items.size());
    }

    @Transactional
    public PaymentResponse capture(String paymentId) {
        PaymentEntity payment = findPayment(paymentId);
        transition(payment, PaymentStatus.CAPTURED, "capture completed");
        return toResponse(payment);
    }

    @Transactional
    public PaymentResponse cancel(String paymentId) {
        PaymentEntity payment = findPayment(paymentId);
        transition(payment, PaymentStatus.CANCELED, "authorization canceled");
        return toResponse(payment);
    }

    @Transactional
    public PaymentResponse refund(String paymentId) {
        PaymentEntity payment = findPayment(paymentId);
        transition(payment, PaymentStatus.REFUNDED, "refund completed");
        return toResponse(payment);
    }

    private PaymentEntity findPayment(String paymentId) {
        return paymentRepository.findById(paymentId)
            .orElseThrow(() -> new BusinessException(ErrorCode.PAYMENT_NOT_FOUND));
    }

    private void transition(PaymentEntity payment, PaymentStatus nextStatus, String reason) {
        PaymentStatus current = payment.getStatus();
        if (!current.canTransitionTo(nextStatus)) {
            throw new BusinessException(
                ErrorCode.INVALID_PAYMENT_STATE,
                "현재 상태(" + current + ")에서는 " + nextStatus + " 로 전이할 수 없습니다."
            );
        }
        Instant now = Instant.now();
        payment.transitionTo(nextStatus, now);
        paymentRepository.save(payment);
        recordEvent(payment, nextStatus.name(), current, nextStatus, reason);
        ledgerService.handlePaymentTransition(payment, current, nextStatus);
        paymentAuditLogService.recordPaymentStatusChanged(payment, current, nextStatus, reason);
    }

    private void recordEvent(
        PaymentEntity payment,
        String eventType,
        PaymentStatus fromStatus,
        PaymentStatus toStatus,
        String payload
    ) {
        paymentEventRepository.save(new PaymentEventEntity(
            payment.getId(),
            eventType,
            fromStatus == null ? null : fromStatus.name(),
            toStatus == null ? null : toStatus.name(),
            payload
        ));
    }

    private PaymentResponse replayOrThrow(IdempotencyKeyEntity existing, String requestHash) {
        if (!existing.getRequestHash().equals(requestHash)) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_MISMATCH);
        }
        return deserialize(existing.getResponseBody());
    }

    private String normalizeIdempotencyKey(String idempotencyKey) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new BusinessException(ErrorCode.IDEMPOTENCY_KEY_REQUIRED);
        }
        return idempotencyKey.trim();
    }

    private void validateAmount(Long amount) {
        if (amount == null || amount <= 0L) {
            throw new BusinessException(ErrorCode.INVALID_PAYMENT_AMOUNT);
        }
    }

    private String normalizeFilter(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String requestHash(PaymentCreateRequest request) {
        String canonical = request.merchantId().trim()
            + "|"
            + request.orderId().trim()
            + "|"
            + request.amount()
            + "|"
            + request.currency().trim().toUpperCase()
            + "|"
            + request.paymentMethodToken().trim();
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] encoded = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(encoded);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 algorithm is required", exception);
        }
    }

    private String nextPaymentId() {
        return "pay_" + UUID.randomUUID().toString().replace("-", "");
    }

    private String serialize(PaymentResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to serialize payment response", exception);
        }
    }

    private PaymentResponse deserialize(String responseBody) {
        try {
            return objectMapper.readValue(responseBody, PaymentResponse.class);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("failed to deserialize payment response", exception);
        }
    }

    private PaymentResponse toResponse(PaymentEntity payment) {
        return new PaymentResponse(
            payment.getId(),
            payment.getMerchantId(),
            payment.getOrderId(),
            payment.getStatus().name(),
            payment.getAmount(),
            payment.getCurrency(),
            payment.getApprovedAt(),
            payment.getCapturedAt(),
            payment.getCanceledAt(),
            payment.getRefundedAt(),
            payment.getCreatedAt()
        );
    }
}

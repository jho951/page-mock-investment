package com.paymentservice.app.domain.reconciliation.dto;

import java.time.Instant;

public record ReconciliationResultResponse(
    Long id,
    Long fileId,
    String externalTransactionId,
    String internalPaymentId,
    String resultType,
    Long externalAmount,
    Long internalAmount,
    String externalStatus,
    String internalStatus,
    Instant createdAt
) {
}

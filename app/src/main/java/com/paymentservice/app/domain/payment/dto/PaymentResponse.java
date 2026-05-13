package com.paymentservice.app.domain.payment.dto;

import java.time.Instant;

public record PaymentResponse(
    String paymentId,
    String merchantId,
    String orderId,
    String status,
    long amount,
    String currency,
    Instant approvedAt,
    Instant capturedAt,
    Instant canceledAt,
    Instant refundedAt,
    Instant createdAt
) {
}

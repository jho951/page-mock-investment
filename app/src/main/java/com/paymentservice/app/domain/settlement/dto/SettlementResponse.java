package com.paymentservice.app.domain.settlement.dto;

import java.time.Instant;
import java.time.LocalDate;

public record SettlementResponse(
    String settlementId,
    String merchantId,
    LocalDate settlementDate,
    long grossAmount,
    long feeAmount,
    long refundAmount,
    long holdAmount,
    long netAmount,
    String status,
    Instant createdAt,
    Instant updatedAt
) {
}

package com.paymentservice.app.domain.reconciliation.dto;

import java.time.Instant;
import java.time.LocalDate;

public record ReconciliationFileResponse(
    Long fileId,
    String fileName,
    String uploadedBy,
    LocalDate businessDate,
    String status,
    long totalResults,
    Instant uploadedAt
) {
}

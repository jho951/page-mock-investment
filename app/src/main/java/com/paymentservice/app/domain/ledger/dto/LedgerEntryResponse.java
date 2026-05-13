package com.paymentservice.app.domain.ledger.dto;

import java.time.Instant;

public record LedgerEntryResponse(
    Long id,
    String transactionId,
    String entryGroupId,
    String accountId,
    String direction,
    long amount,
    String currency,
    String reason,
    String referenceType,
    String referenceId,
    Long reversalOfEntryId,
    Instant createdAt
) {
}

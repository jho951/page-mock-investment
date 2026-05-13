package com.paymentservice.app.domain.settlement.dto;

import java.time.LocalDate;
import java.util.List;

public record SettlementBatchResponse(
    LocalDate settlementDate,
    List<SettlementResponse> items,
    long count
) {
}

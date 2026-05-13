package com.paymentservice.app.domain.reconciliation.constant;

public enum ReconciliationResultType {
    MATCHED,
    MISSING_INTERNAL,
    MISSING_EXTERNAL,
    AMOUNT_MISMATCH,
    STATUS_MISMATCH
}

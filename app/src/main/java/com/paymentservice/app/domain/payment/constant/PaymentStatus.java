package com.paymentservice.app.domain.payment.constant;

public enum PaymentStatus {
    READY,
    AUTHORIZING,
    AUTHORIZED,
    CAPTURED,
    CANCELED,
    REFUNDED,
    FAILED;

    public boolean canTransitionTo(PaymentStatus next) {
        if (next == null) {
            return false;
        }
        return switch (this) {
            case READY -> next == AUTHORIZING;
            case AUTHORIZING -> next == AUTHORIZED || next == FAILED;
            case AUTHORIZED -> next == CAPTURED || next == CANCELED;
            case CAPTURED -> next == REFUNDED;
            case CANCELED, REFUNDED, FAILED -> false;
        };
    }
}

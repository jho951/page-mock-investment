package com.paymentservice.app.domain.payment.dto;

import java.util.List;

public record PaymentListResponse(
    List<PaymentResponse> items,
    long count
) {
}

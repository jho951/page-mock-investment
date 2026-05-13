package com.paymentservice.app.domain.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

public record PaymentCreateRequest(
    @NotBlank String merchantId,
    @NotBlank String orderId,
    @NotNull @Positive Long amount,
    @NotBlank @Size(min = 3, max = 3) String currency,
    @NotBlank String paymentMethodToken
) {
}

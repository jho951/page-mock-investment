package com.paymentservice.app.domain.payment.controller;

import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import com.paymentservice.app.domain.payment.dto.PaymentCreateRequest;
import com.paymentservice.app.domain.payment.dto.PaymentListResponse;
import com.paymentservice.app.domain.payment.dto.PaymentResponse;
import com.paymentservice.app.domain.payment.service.PaymentService;
import com.paymentservice.common.base.constant.SuccessCode;
import com.paymentservice.common.base.dto.GlobalResponse;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/payments")
public class PaymentController {

    private final PaymentService paymentService;

    public PaymentController(PaymentService paymentService) {
        this.paymentService = paymentService;
    }

    @PostMapping
    public ResponseEntity<GlobalResponse<PaymentResponse>> createPayment(
        @RequestHeader("Idempotency-Key") String idempotencyKey,
        @Valid @RequestBody PaymentCreateRequest request
    ) {
        PaymentResponse response = paymentService.createPayment(idempotencyKey, request);
        return GlobalResponse.success(SuccessCode.PAYMENT_CREATE_SUCCESS, response);
    }

    @GetMapping("/{paymentId}")
    public ResponseEntity<GlobalResponse<PaymentResponse>> getPayment(@PathVariable String paymentId) {
        return GlobalResponse.success(SuccessCode.PAYMENT_GET_SUCCESS, paymentService.getPayment(paymentId));
    }

    @GetMapping
    public ResponseEntity<GlobalResponse<PaymentListResponse>> listPayments(
        @RequestParam(required = false) String merchantId,
        @RequestParam(required = false) String orderId,
        @RequestParam(required = false) PaymentStatus status
    ) {
        return GlobalResponse.success(
            SuccessCode.PAYMENT_LIST_SUCCESS,
            paymentService.listPayments(merchantId, orderId, status)
        );
    }

    @PostMapping("/{paymentId}/capture")
    public ResponseEntity<GlobalResponse<PaymentResponse>> capture(@PathVariable String paymentId) {
        return GlobalResponse.success(SuccessCode.PAYMENT_CAPTURE_SUCCESS, paymentService.capture(paymentId));
    }

    @PostMapping("/{paymentId}/cancel")
    public ResponseEntity<GlobalResponse<PaymentResponse>> cancel(@PathVariable String paymentId) {
        return GlobalResponse.success(SuccessCode.PAYMENT_CANCEL_SUCCESS, paymentService.cancel(paymentId));
    }

    @PostMapping("/{paymentId}/refunds")
    public ResponseEntity<GlobalResponse<PaymentResponse>> refund(@PathVariable String paymentId) {
        return GlobalResponse.success(SuccessCode.PAYMENT_REFUND_SUCCESS, paymentService.refund(paymentId));
    }
}

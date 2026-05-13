package com.paymentservice.app.domain.admin.controller;

import com.paymentservice.app.domain.audit.PaymentAuditLogService;
import com.paymentservice.app.domain.audit.dto.AuditLogResponse;
import com.paymentservice.app.domain.ledger.constant.LedgerReason;
import com.paymentservice.app.domain.ledger.dto.LedgerEntryResponse;
import com.paymentservice.app.domain.ledger.service.LedgerService;
import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import com.paymentservice.app.domain.payment.dto.PaymentListResponse;
import com.paymentservice.app.domain.payment.dto.PaymentResponse;
import com.paymentservice.app.domain.payment.service.PaymentService;
import com.paymentservice.app.domain.reconciliation.dto.ReconciliationResultResponse;
import com.paymentservice.app.domain.reconciliation.service.ReconciliationService;
import com.paymentservice.app.domain.settlement.dto.SettlementResponse;
import com.paymentservice.app.domain.settlement.service.SettlementService;
import com.paymentservice.common.base.constant.SuccessCode;
import com.paymentservice.common.base.dto.GlobalResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/admin")
public class AdminController {

    private final PaymentService paymentService;
    private final SettlementService settlementService;
    private final ReconciliationService reconciliationService;
    private final LedgerService ledgerService;
    private final PaymentAuditLogService paymentAuditLogService;

    public AdminController(
        PaymentService paymentService,
        SettlementService settlementService,
        ReconciliationService reconciliationService,
        LedgerService ledgerService,
        PaymentAuditLogService paymentAuditLogService
    ) {
        this.paymentService = paymentService;
        this.settlementService = settlementService;
        this.reconciliationService = reconciliationService;
        this.ledgerService = ledgerService;
        this.paymentAuditLogService = paymentAuditLogService;
    }

    @GetMapping("/payments")
    public ResponseEntity<GlobalResponse<PaymentListResponse>> getPayments(
        @RequestParam(required = false) String merchantId,
        @RequestParam(required = false) String orderId,
        @RequestParam(required = false) PaymentStatus status
    ) {
        paymentAuditLogService.recordAdminQuery(
            "ADMIN_PAYMENT_LIST_QUERY",
            "PAYMENT",
            merchantId == null ? "ALL" : merchantId,
            Map.of("orderId", orderId == null ? "" : orderId, "status", status == null ? "" : status.name())
        );
        return GlobalResponse.success(
            SuccessCode.PAYMENT_LIST_SUCCESS,
            paymentService.listPayments(merchantId, orderId, status)
        );
    }

    @GetMapping("/payments/{paymentId}")
    public ResponseEntity<GlobalResponse<PaymentResponse>> getPayment(@PathVariable String paymentId) {
        paymentAuditLogService.recordAdminQuery("ADMIN_PAYMENT_GET_QUERY", "PAYMENT", paymentId, Map.of());
        return GlobalResponse.success(SuccessCode.PAYMENT_GET_SUCCESS, paymentService.getPayment(paymentId));
    }

    @GetMapping("/settlements")
    public ResponseEntity<GlobalResponse<List<SettlementResponse>>> getSettlements(
        @RequestParam(required = false) String merchantId,
        @RequestParam(required = false) LocalDate settlementDate
    ) {
        paymentAuditLogService.recordAdminQuery(
            "ADMIN_SETTLEMENT_LIST_QUERY",
            "SETTLEMENT",
            merchantId == null ? "ALL" : merchantId,
            Map.of("settlementDate", settlementDate == null ? "" : settlementDate.toString())
        );
        return GlobalResponse.success(
            SuccessCode.SETTLEMENT_LIST_SUCCESS,
            settlementService.getSettlements(merchantId, settlementDate)
        );
    }

    @GetMapping("/reconciliations/results")
    public ResponseEntity<GlobalResponse<List<ReconciliationResultResponse>>> getReconciliationResults(
        @RequestParam Long fileId
    ) {
        paymentAuditLogService.recordAdminQuery(
            "ADMIN_RECONCILIATION_RESULT_QUERY",
            "RECONCILIATION_FILE",
            Long.toString(fileId),
            Map.of()
        );
        return GlobalResponse.success(
            SuccessCode.RECONCILIATION_RESULT_LIST_SUCCESS,
            reconciliationService.getResults(fileId)
        );
    }

    @GetMapping("/audit-logs")
    public ResponseEntity<GlobalResponse<List<AuditLogResponse>>> getAuditLogs(
        @RequestParam(required = false) String targetType,
        @RequestParam(required = false) String targetId
    ) {
        paymentAuditLogService.recordAdminQuery(
            "ADMIN_AUDIT_LOG_QUERY",
            targetType == null ? "AUDIT_LOG" : targetType,
            targetId == null ? "ALL" : targetId,
            Map.of()
        );
        return GlobalResponse.success(
            SuccessCode.AUDIT_LOG_LIST_SUCCESS,
            paymentAuditLogService.getAuditLogs(targetType, targetId)
        );
    }

    @GetMapping("/ledger-entries")
    public ResponseEntity<GlobalResponse<List<LedgerEntryResponse>>> getLedgerEntries(
        @RequestParam(required = false) String referenceType,
        @RequestParam(required = false) String referenceId,
        @RequestParam(required = false) LedgerReason reason
    ) {
        paymentAuditLogService.recordAdminQuery(
            "ADMIN_LEDGER_QUERY",
            referenceType == null ? "LEDGER" : referenceType,
            referenceId == null ? "ALL" : referenceId,
            Map.of("reason", reason == null ? "" : reason.name())
        );
        return GlobalResponse.success(
            SuccessCode.LEDGER_ENTRY_LIST_SUCCESS,
            ledgerService.getLedgerEntries(referenceType, referenceId, reason)
        );
    }
}

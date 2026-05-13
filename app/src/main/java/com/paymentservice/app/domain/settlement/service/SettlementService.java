package com.paymentservice.app.domain.settlement.service;

import com.paymentservice.app.domain.audit.PaymentAuditLogService;
import com.paymentservice.app.domain.ledger.service.LedgerService;
import com.paymentservice.app.domain.payment.entity.PaymentEntity;
import com.paymentservice.app.domain.payment.repository.PaymentRepository;
import com.paymentservice.app.domain.settlement.constant.SettlementItemType;
import com.paymentservice.app.domain.settlement.constant.SettlementStatus;
import com.paymentservice.app.domain.settlement.dto.SettlementBatchResponse;
import com.paymentservice.app.domain.settlement.dto.SettlementResponse;
import com.paymentservice.app.domain.settlement.entity.SettlementEntity;
import com.paymentservice.app.domain.settlement.entity.SettlementItemEntity;
import com.paymentservice.app.domain.settlement.repository.SettlementItemRepository;
import com.paymentservice.app.domain.settlement.repository.SettlementRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SettlementService {

    private static final long DEFAULT_FEE_BPS = 300L;

    private final PaymentRepository paymentRepository;
    private final SettlementRepository settlementRepository;
    private final SettlementItemRepository settlementItemRepository;
    private final LedgerService ledgerService;
    private final PaymentAuditLogService paymentAuditLogService;

    public SettlementService(
        PaymentRepository paymentRepository,
        SettlementRepository settlementRepository,
        SettlementItemRepository settlementItemRepository,
        LedgerService ledgerService,
        PaymentAuditLogService paymentAuditLogService
    ) {
        this.paymentRepository = paymentRepository;
        this.settlementRepository = settlementRepository;
        this.settlementItemRepository = settlementItemRepository;
        this.ledgerService = ledgerService;
        this.paymentAuditLogService = paymentAuditLogService;
    }

    @Transactional
    public SettlementBatchResponse createDailySettlements(LocalDate settlementDate) {
        LocalDate targetDate = settlementDate == null ? LocalDate.now(ZoneOffset.UTC) : settlementDate;
        Instant start = targetDate.atStartOfDay().toInstant(ZoneOffset.UTC);
        Instant end = targetDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);

        List<PaymentEntity> capturedPayments = paymentRepository.findCapturedBetween(start, end);
        List<PaymentEntity> refundedPayments = paymentRepository.findRefundedBetween(start, end);

        Set<String> merchantIds = new LinkedHashSet<>();
        capturedPayments.forEach(payment -> merchantIds.add(payment.getMerchantId()));
        refundedPayments.forEach(payment -> merchantIds.add(payment.getMerchantId()));

        List<SettlementResponse> responses = new ArrayList<>();
        for (String merchantId : merchantIds) {
            SettlementEntity existing = settlementRepository.findByMerchantIdAndSettlementDate(merchantId, targetDate).orElse(null);
            if (existing != null) {
                responses.add(toResponse(existing));
                continue;
            }

            List<PaymentEntity> merchantCaptured = capturedPayments.stream()
                .filter(payment -> merchantId.equals(payment.getMerchantId()))
                .toList();
            List<PaymentEntity> merchantRefunded = refundedPayments.stream()
                .filter(payment -> merchantId.equals(payment.getMerchantId()))
                .toList();

            long grossAmount = merchantCaptured.stream().mapToLong(PaymentEntity::getAmount).sum();
            long feeAmount = grossAmount * DEFAULT_FEE_BPS / 10_000L;
            long refundAmount = merchantRefunded.stream().mapToLong(PaymentEntity::getAmount).sum();
            long holdAmount = 0L;
            long netAmount = grossAmount - feeAmount - refundAmount - holdAmount;
            SettlementStatus status = netAmount > 0L ? SettlementStatus.PENDING_PAYOUT : SettlementStatus.CALCULATED;
            String settlementId = nextSettlementId();
            SettlementEntity settlement = new SettlementEntity(
                settlementId,
                merchantId,
                targetDate,
                grossAmount,
                feeAmount,
                refundAmount,
                holdAmount,
                netAmount,
                status
            );
            settlementRepository.save(settlement);

            List<SettlementItemEntity> items = new ArrayList<>();
            merchantCaptured.forEach(payment -> items.add(new SettlementItemEntity(
                settlementId, payment.getId(), payment.getAmount(), SettlementItemType.SALE
            )));
            if (feeAmount > 0L) {
                items.add(new SettlementItemEntity(settlementId, null, feeAmount, SettlementItemType.FEE));
            }
            merchantRefunded.forEach(payment -> items.add(new SettlementItemEntity(
                settlementId, payment.getId(), payment.getAmount(), SettlementItemType.REFUND
            )));
            settlementItemRepository.saveAll(items);

            if (netAmount > 0L) {
                String currency = !merchantCaptured.isEmpty() ? merchantCaptured.get(0).getCurrency()
                    : (!merchantRefunded.isEmpty() ? merchantRefunded.get(0).getCurrency() : "KRW");
                ledgerService.recordSettlementPosting(settlementId, merchantId, netAmount, currency);
            }

            Map<String, String> metadata = new LinkedHashMap<>();
            metadata.put("merchantId", merchantId);
            metadata.put("settlementDate", targetDate.toString());
            metadata.put("grossAmount", Long.toString(grossAmount));
            metadata.put("feeAmount", Long.toString(feeAmount));
            metadata.put("refundAmount", Long.toString(refundAmount));
            metadata.put("netAmount", Long.toString(netAmount));
            paymentAuditLogService.recordSettlementAction(
                "SETTLEMENT_CREATED",
                merchantId,
                settlementId,
                "SUCCESS",
                "daily settlement created",
                metadata
            );

            responses.add(toResponse(settlement));
        }

        responses.sort(Comparator.comparing(SettlementResponse::merchantId));
        return new SettlementBatchResponse(targetDate, responses, responses.size());
    }

    @Transactional(readOnly = true)
    public List<SettlementResponse> getSettlements(String merchantId, LocalDate settlementDate) {
        return settlementRepository.findByFilters(normalize(merchantId), settlementDate).stream()
            .map(this::toResponse)
            .toList();
    }

    private SettlementResponse toResponse(SettlementEntity settlement) {
        return new SettlementResponse(
            settlement.getId(),
            settlement.getMerchantId(),
            settlement.getSettlementDate(),
            settlement.getGrossAmount(),
            settlement.getFeeAmount(),
            settlement.getRefundAmount(),
            settlement.getHoldAmount(),
            settlement.getNetAmount(),
            settlement.getStatus().name(),
            settlement.getCreatedAt(),
            settlement.getUpdatedAt()
        );
    }

    private String nextSettlementId() {
        return "stl_" + UUID.randomUUID().toString().replace("-", "");
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

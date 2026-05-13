package com.paymentservice.app.domain.ledger.service;

import com.paymentservice.app.domain.ledger.constant.LedgerDirection;
import com.paymentservice.app.domain.ledger.constant.LedgerReason;
import com.paymentservice.app.domain.ledger.dto.LedgerEntryResponse;
import com.paymentservice.app.domain.ledger.entity.LedgerEntryEntity;
import com.paymentservice.app.domain.ledger.repository.LedgerEntryRepository;
import com.paymentservice.app.domain.payment.constant.PaymentStatus;
import com.paymentservice.app.domain.payment.entity.PaymentEntity;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LedgerService {

    private static final String ACCOUNT_CUSTOMER_FUNDS_IN_TRANSIT = "CUSTOMER_FUNDS_IN_TRANSIT";
    private static final String ACCOUNT_CUSTOMER_REFUND_PAYABLE = "CUSTOMER_REFUND_PAYABLE";
    private static final String ACCOUNT_MERCHANT_PAYABLE = "MERCHANT_PAYABLE";
    private static final String ACCOUNT_MERCHANT_PAYOUT_PENDING = "MERCHANT_PAYOUT_PENDING";

    private final LedgerEntryRepository ledgerEntryRepository;

    public LedgerService(LedgerEntryRepository ledgerEntryRepository) {
        this.ledgerEntryRepository = ledgerEntryRepository;
    }

    @Transactional
    public void handlePaymentTransition(PaymentEntity payment, PaymentStatus from, PaymentStatus to) {
        if (to == PaymentStatus.AUTHORIZED) {
            postBalancedEntries(List.of(
                newEntry(payment.getId(), nextEntryGroupId(), ACCOUNT_CUSTOMER_FUNDS_IN_TRANSIT, LedgerDirection.DEBIT,
                    payment.getAmount(), payment.getCurrency(), LedgerReason.PAYMENT, "PAYMENT", payment.getId(), null),
                newEntry(payment.getId(), null, ACCOUNT_MERCHANT_PAYABLE, LedgerDirection.CREDIT,
                    payment.getAmount(), payment.getCurrency(), LedgerReason.PAYMENT, "PAYMENT", payment.getId(), null)
            ));
            return;
        }

        if (to == PaymentStatus.CANCELED) {
            reversePaymentAuthorization(payment);
            return;
        }

        if (to == PaymentStatus.REFUNDED) {
            postBalancedEntries(List.of(
                newEntry(payment.getId(), nextEntryGroupId(), ACCOUNT_MERCHANT_PAYABLE, LedgerDirection.DEBIT,
                    payment.getAmount(), payment.getCurrency(), LedgerReason.REFUND, "PAYMENT", payment.getId(), null),
                newEntry(payment.getId(), null, ACCOUNT_CUSTOMER_REFUND_PAYABLE, LedgerDirection.CREDIT,
                    payment.getAmount(), payment.getCurrency(), LedgerReason.REFUND, "PAYMENT", payment.getId(), null)
            ));
        }
    }

    @Transactional
    public void recordSettlementPosting(String settlementId, String merchantId, long amount, String currency) {
        if (amount <= 0L) {
            return;
        }
        postBalancedEntries(List.of(
            newEntry(settlementId, nextEntryGroupId(), ACCOUNT_MERCHANT_PAYABLE, LedgerDirection.DEBIT, amount, currency,
                LedgerReason.SETTLEMENT, "SETTLEMENT", settlementId, null),
            newEntry(settlementId, null, ACCOUNT_MERCHANT_PAYOUT_PENDING, LedgerDirection.CREDIT, amount, currency,
                LedgerReason.SETTLEMENT, "SETTLEMENT", settlementId, null)
        ));
    }

    @Transactional(readOnly = true)
    public List<LedgerEntryResponse> getLedgerEntries(String referenceType, String referenceId, LedgerReason reason) {
        String normalizedType = normalize(referenceType);
        String normalizedId = normalize(referenceId);
        return ledgerEntryRepository.findByFilters(normalizedType, normalizedId, reason).stream()
            .map(this::toResponse)
            .toList();
    }

    private void reversePaymentAuthorization(PaymentEntity payment) {
        List<LedgerEntryEntity> originals = ledgerEntryRepository
            .findByReferenceTypeAndReferenceIdAndReasonOrderByCreatedAtAscIdAsc("PAYMENT", payment.getId(), LedgerReason.PAYMENT)
            .stream()
            .filter(entry -> entry.getReversalOfEntryId() == null)
            .toList();

        if (originals.isEmpty()) {
            return;
        }

        String entryGroupId = nextEntryGroupId();
        List<LedgerEntryEntity> reversals = new ArrayList<>();
        for (LedgerEntryEntity original : originals) {
            reversals.add(new LedgerEntryEntity(
                payment.getId(),
                entryGroupId,
                original.getAccountId(),
                original.getDirection() == LedgerDirection.DEBIT ? LedgerDirection.CREDIT : LedgerDirection.DEBIT,
                original.getAmount(),
                original.getCurrency(),
                LedgerReason.PAYMENT,
                original.getReferenceType(),
                original.getReferenceId(),
                original.getId()
            ));
        }
        postBalancedEntries(reversals);
    }

    private LedgerEntryEntity newEntry(
        String transactionId,
        String entryGroupId,
        String accountId,
        LedgerDirection direction,
        long amount,
        String currency,
        LedgerReason reason,
        String referenceType,
        String referenceId,
        Long reversalOfEntryId
    ) {
        return new LedgerEntryEntity(
            transactionId,
            entryGroupId,
            accountId,
            direction,
            amount,
            currency,
            reason,
            referenceType,
            referenceId,
            reversalOfEntryId
        );
    }

    private void postBalancedEntries(List<LedgerEntryEntity> entries) {
        if (entries == null || entries.isEmpty()) {
            return;
        }
        String entryGroupId = entries.get(0).getEntryGroupId() == null || entries.get(0).getEntryGroupId().isBlank()
            ? nextEntryGroupId()
            : entries.get(0).getEntryGroupId();

        long debit = 0L;
        long credit = 0L;
        List<LedgerEntryEntity> normalized = new ArrayList<>();
        for (LedgerEntryEntity entry : entries) {
            LedgerEntryEntity normalizedEntry = new LedgerEntryEntity(
                entry.getTransactionId(),
                entryGroupId,
                entry.getAccountId(),
                entry.getDirection(),
                entry.getAmount(),
                entry.getCurrency(),
                entry.getReason(),
                entry.getReferenceType(),
                entry.getReferenceId(),
                entry.getReversalOfEntryId()
            );
            normalized.add(normalizedEntry);
            if (entry.getDirection() == LedgerDirection.DEBIT) {
                debit += entry.getAmount();
            } else {
                credit += entry.getAmount();
            }
        }

        if (debit != credit) {
            throw new IllegalStateException("ledger entries must be balanced");
        }
        ledgerEntryRepository.saveAll(normalized);
    }

    private String nextEntryGroupId() {
        return "legd_" + UUID.randomUUID().toString().replace("-", "");
    }

    private LedgerEntryResponse toResponse(LedgerEntryEntity entity) {
        return new LedgerEntryResponse(
            entity.getId(),
            entity.getTransactionId(),
            entity.getEntryGroupId(),
            entity.getAccountId(),
            entity.getDirection().name(),
            entity.getAmount(),
            entity.getCurrency(),
            entity.getReason().name(),
            entity.getReferenceType(),
            entity.getReferenceId(),
            entity.getReversalOfEntryId(),
            entity.getCreatedAt()
        );
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}

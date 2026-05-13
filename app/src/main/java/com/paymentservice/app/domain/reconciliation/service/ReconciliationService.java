package com.paymentservice.app.domain.reconciliation.service;

import com.paymentservice.app.domain.audit.PaymentAuditLogService;
import com.paymentservice.app.domain.payment.entity.PaymentEntity;
import com.paymentservice.app.domain.payment.repository.PaymentRepository;
import com.paymentservice.app.domain.reconciliation.constant.ReconciliationFileStatus;
import com.paymentservice.app.domain.reconciliation.constant.ReconciliationResultType;
import com.paymentservice.app.domain.reconciliation.dto.ReconciliationFileResponse;
import com.paymentservice.app.domain.reconciliation.dto.ReconciliationResultResponse;
import com.paymentservice.app.domain.reconciliation.entity.ReconciliationFileEntity;
import com.paymentservice.app.domain.reconciliation.entity.ReconciliationResultEntity;
import com.paymentservice.app.domain.reconciliation.repository.ReconciliationFileRepository;
import com.paymentservice.app.domain.reconciliation.repository.ReconciliationResultRepository;
import com.paymentservice.common.base.constant.ErrorCode;
import com.paymentservice.common.base.exception.BusinessException;
import com.paymentservice.common.web.ContractHeaders;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;
import org.springframework.web.multipart.MultipartFile;

@Service
public class ReconciliationService {

    private final ReconciliationFileRepository reconciliationFileRepository;
    private final ReconciliationResultRepository reconciliationResultRepository;
    private final PaymentRepository paymentRepository;
    private final PaymentAuditLogService paymentAuditLogService;

    public ReconciliationService(
        ReconciliationFileRepository reconciliationFileRepository,
        ReconciliationResultRepository reconciliationResultRepository,
        PaymentRepository paymentRepository,
        PaymentAuditLogService paymentAuditLogService
    ) {
        this.reconciliationFileRepository = reconciliationFileRepository;
        this.reconciliationResultRepository = reconciliationResultRepository;
        this.paymentRepository = paymentRepository;
        this.paymentAuditLogService = paymentAuditLogService;
    }

    @Transactional
    public ReconciliationFileResponse uploadAndCompare(MultipartFile file, LocalDate businessDate) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException(ErrorCode.RECONCILIATION_FILE_REQUIRED);
        }
        if (businessDate == null) {
            throw new BusinessException(ErrorCode.INVALID_SETTLEMENT_DATE);
        }

        ReconciliationFileEntity fileEntity = new ReconciliationFileEntity(
            file.getOriginalFilename() == null ? "reconciliation.csv" : file.getOriginalFilename(),
            businessDate,
            resolveUserId(),
            ReconciliationFileStatus.UPLOADED
        );
        reconciliationFileRepository.save(fileEntity);

        try {
            List<ExternalTransaction> externalTransactions = parse(file);
            fileEntity.changeStatus(ReconciliationFileStatus.PROCESSING);
            reconciliationFileRepository.save(fileEntity);

            Instant start = businessDate.atStartOfDay().toInstant(ZoneOffset.UTC);
            Instant end = businessDate.plusDays(1).atStartOfDay().toInstant(ZoneOffset.UTC);
            List<PaymentEntity> internalPayments = paymentRepository.findApprovedBetween(start, end);
            Map<String, PaymentEntity> internalByPaymentId = new LinkedHashMap<>();
            internalPayments.forEach(payment -> internalByPaymentId.put(payment.getId(), payment));

            List<ReconciliationResultEntity> results = new ArrayList<>();
            Map<String, Boolean> matchedPayments = new LinkedHashMap<>();

            for (ExternalTransaction external : externalTransactions) {
                PaymentEntity internal = external.paymentId() == null ? null : internalByPaymentId.get(external.paymentId());
                if (internal == null) {
                    results.add(new ReconciliationResultEntity(
                        fileEntity.getId(),
                        external.externalTransactionId(),
                        external.paymentId(),
                        ReconciliationResultType.MISSING_INTERNAL,
                        external.amount(),
                        null,
                        external.status(),
                        null
                    ));
                    continue;
                }

                matchedPayments.put(internal.getId(), true);
                ReconciliationResultType resultType = resolveResultType(external, internal);
                results.add(new ReconciliationResultEntity(
                    fileEntity.getId(),
                    external.externalTransactionId(),
                    internal.getId(),
                    resultType,
                    external.amount(),
                    internal.getAmount(),
                    external.status(),
                    internal.getStatus().name()
                ));
            }

            for (PaymentEntity internal : internalPayments) {
                if (matchedPayments.containsKey(internal.getId())) {
                    continue;
                }
                results.add(new ReconciliationResultEntity(
                    fileEntity.getId(),
                    null,
                    internal.getId(),
                    ReconciliationResultType.MISSING_EXTERNAL,
                    null,
                    internal.getAmount(),
                    null,
                    internal.getStatus().name()
                ));
            }

            reconciliationResultRepository.saveAll(results);
            fileEntity.changeStatus(ReconciliationFileStatus.COMPLETED);
            reconciliationFileRepository.save(fileEntity);

            Map<String, String> metadata = new LinkedHashMap<>();
            metadata.put("businessDate", businessDate.toString());
            metadata.put("fileName", fileEntity.getFileName());
            metadata.put("resultCount", Integer.toString(results.size()));
            paymentAuditLogService.recordReconciliationAction(
                "RECONCILIATION_FILE_PROCESSED",
                Long.toString(fileEntity.getId()),
                "SUCCESS",
                "reconciliation completed",
                metadata
            );

            return toFileResponse(fileEntity, results.size());
        } catch (IOException | IllegalArgumentException exception) {
            fileEntity.changeStatus(ReconciliationFileStatus.FAILED);
            reconciliationFileRepository.save(fileEntity);
            throw new BusinessException(ErrorCode.RECONCILIATION_FILE_INVALID, exception.getMessage());
        }
    }

    @Transactional(readOnly = true)
    public List<ReconciliationResultResponse> getResults(Long fileId) {
        if (fileId == null) {
            throw new BusinessException(ErrorCode.RECONCILIATION_FILE_NOT_FOUND);
        }
        reconciliationFileRepository.findById(fileId)
            .orElseThrow(() -> new BusinessException(ErrorCode.RECONCILIATION_FILE_NOT_FOUND));
        return reconciliationResultRepository.findByFileIdOrderByCreatedAtAscIdAsc(fileId).stream()
            .map(this::toResultResponse)
            .toList();
    }

    private ReconciliationResultType resolveResultType(ExternalTransaction external, PaymentEntity internal) {
        if (external.amount() != internal.getAmount()) {
            return ReconciliationResultType.AMOUNT_MISMATCH;
        }
        if (!external.status().equalsIgnoreCase(internal.getStatus().name())) {
            return ReconciliationResultType.STATUS_MISMATCH;
        }
        return ReconciliationResultType.MATCHED;
    }

    private List<ExternalTransaction> parse(MultipartFile file) throws IOException {
        String content = new String(file.getBytes(), StandardCharsets.UTF_8);
        String[] lines = content.replace("\r\n", "\n").replace('\r', '\n').split("\n");
        if (lines.length < 2) {
            throw new IllegalArgumentException("CSV must include header and at least one row");
        }

        String[] header = lines[0].split(",");
        Map<String, Integer> headerIndex = new LinkedHashMap<>();
        for (int index = 0; index < header.length; index++) {
            headerIndex.put(header[index].trim(), index);
        }
        requireHeader(headerIndex, "externalTransactionId");
        requireHeader(headerIndex, "paymentId");
        requireHeader(headerIndex, "amount");
        requireHeader(headerIndex, "status");

        List<ExternalTransaction> transactions = new ArrayList<>();
        for (int lineIndex = 1; lineIndex < lines.length; lineIndex++) {
            String line = lines[lineIndex].trim();
            if (line.isEmpty()) {
                continue;
            }
            String[] values = line.split(",", -1);
            String externalTransactionId = value(values, headerIndex.get("externalTransactionId"));
            String paymentId = normalize(value(values, headerIndex.get("paymentId")));
            Long amount = Long.parseLong(value(values, headerIndex.get("amount")));
            String status = value(values, headerIndex.get("status")).toUpperCase();
            transactions.add(new ExternalTransaction(externalTransactionId, paymentId, amount, status));
        }
        return transactions;
    }

    private void requireHeader(Map<String, Integer> headerIndex, String headerName) {
        if (!headerIndex.containsKey(headerName)) {
            throw new IllegalArgumentException("missing header: " + headerName);
        }
    }

    private String value(String[] values, Integer index) {
        if (index == null || index < 0 || index >= values.length) {
            return "";
        }
        return values[index].trim();
    }

    private ReconciliationFileResponse toFileResponse(ReconciliationFileEntity entity, long totalResults) {
        return new ReconciliationFileResponse(
            entity.getId(),
            entity.getFileName(),
            entity.getUploadedBy(),
            entity.getBusinessDate(),
            entity.getStatus().name(),
            totalResults,
            entity.getUploadedAt()
        );
    }

    private ReconciliationResultResponse toResultResponse(ReconciliationResultEntity entity) {
        return new ReconciliationResultResponse(
            entity.getId(),
            entity.getFileId(),
            entity.getExternalTransactionId(),
            entity.getInternalPaymentId(),
            entity.getResultType().name(),
            entity.getExternalAmount(),
            entity.getInternalAmount(),
            entity.getExternalStatus(),
            entity.getInternalStatus(),
            entity.getCreatedAt()
        );
    }

    private String resolveUserId() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attributes)) {
            return "system";
        }
        String userId = attributes.getRequest().getHeader(ContractHeaders.USER_ID);
        return userId == null || userId.isBlank() ? "system" : userId;
    }

    private String normalize(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private record ExternalTransaction(String externalTransactionId, String paymentId, Long amount, String status) {
    }
}

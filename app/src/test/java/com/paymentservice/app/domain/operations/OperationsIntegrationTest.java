package com.paymentservice.app.domain.operations;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentservice.app.domain.audit.repository.AuditLogRepository;
import com.paymentservice.app.domain.ledger.repository.LedgerEntryRepository;
import com.paymentservice.app.domain.payment.repository.IdempotencyKeyRepository;
import com.paymentservice.app.domain.payment.repository.PaymentEventRepository;
import com.paymentservice.app.domain.payment.repository.PaymentRepository;
import com.paymentservice.app.domain.reconciliation.repository.ReconciliationFileRepository;
import com.paymentservice.app.domain.reconciliation.repository.ReconciliationResultRepository;
import com.paymentservice.app.domain.settlement.repository.SettlementItemRepository;
import com.paymentservice.app.domain.settlement.repository.SettlementRepository;
import java.time.LocalDate;
import java.time.ZoneOffset;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class OperationsIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private PaymentRepository paymentRepository;

    @Autowired
    private PaymentEventRepository paymentEventRepository;

    @Autowired
    private IdempotencyKeyRepository idempotencyKeyRepository;

    @Autowired
    private LedgerEntryRepository ledgerEntryRepository;

    @Autowired
    private SettlementItemRepository settlementItemRepository;

    @Autowired
    private SettlementRepository settlementRepository;

    @Autowired
    private ReconciliationResultRepository reconciliationResultRepository;

    @Autowired
    private ReconciliationFileRepository reconciliationFileRepository;

    @Autowired
    private AuditLogRepository auditLogRepository;

    @BeforeEach
    void setUp() {
        reconciliationResultRepository.deleteAll();
        reconciliationFileRepository.deleteAll();
        settlementItemRepository.deleteAll();
        settlementRepository.deleteAll();
        ledgerEntryRepository.deleteAll();
        paymentEventRepository.deleteAll();
        idempotencyKeyRepository.deleteAll();
        paymentRepository.deleteAll();
        auditLogRepository.deleteAll();
    }

    @Test
    void ledgerSettlementReconciliationAndAdminApisWorkTogether() throws Exception {
        String merchantId = "merchant_ops_001";
        String refundedPaymentId = createPayment(merchantId, "order_refund", 45000, "idem_refund");
        String capturedPaymentId = createPayment(merchantId, "order_capture", 30000, "idem_capture");
        String canceledPaymentId = createPayment(merchantId, "order_cancel", 10000, "idem_cancel");

        mockMvc.perform(post("/payments/{paymentId}/capture", refundedPaymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("CAPTURED"));

        mockMvc.perform(post("/payments/{paymentId}/refunds", refundedPaymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("REFUNDED"));

        mockMvc.perform(post("/payments/{paymentId}/capture", capturedPaymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("CAPTURED"));

        mockMvc.perform(post("/payments/{paymentId}/cancel", canceledPaymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("CANCELED"));

        mockMvc.perform(get("/admin/ledger-entries")
                .param("referenceType", "PAYMENT")
                .param("referenceId", canceledPaymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(4));

        String settlementDate = LocalDate.now(ZoneOffset.UTC).toString();
        MvcResult settlementResult = mockMvc.perform(post("/settlements/daily")
                .param("settlementDate", settlementDate))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.count").value(1))
            .andExpect(jsonPath("$.data.items[0].merchantId").value(merchantId))
            .andExpect(jsonPath("$.data.items[0].grossAmount").value(75000))
            .andExpect(jsonPath("$.data.items[0].feeAmount").value(2250))
            .andExpect(jsonPath("$.data.items[0].refundAmount").value(45000))
            .andExpect(jsonPath("$.data.items[0].netAmount").value(27750))
            .andReturn();

        String settlementId = objectMapper.readTree(settlementResult.getResponse().getContentAsString())
            .path("data")
            .path("items")
            .get(0)
            .path("settlementId")
            .asText();

        mockMvc.perform(get("/admin/ledger-entries")
                .param("referenceType", "SETTLEMENT")
                .param("referenceId", settlementId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(2));

        MockMultipartFile file = new MockMultipartFile(
            "file",
            "pg-transactions.csv",
            "text/csv",
            (
                "externalTransactionId,paymentId,amount,status\n"
                    + "ext-1," + refundedPaymentId + ",45000,CAPTURED\n"
                    + "ext-2," + capturedPaymentId + ",30000,CAPTURED\n"
                    + "ext-3," + canceledPaymentId + ",10000,CANCELED\n"
                    + "ext-4,pay_missing,9000,AUTHORIZED\n"
            ).getBytes()
        );

        MvcResult reconciliationResult = mockMvc.perform(multipart("/reconciliations/files")
                .file(file)
                .param("businessDate", settlementDate)
                .header("X-User-Id", "admin-1"))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.data.status").value("COMPLETED"))
            .andExpect(jsonPath("$.data.totalResults").value(4))
            .andReturn();

        long fileId = objectMapper.readTree(reconciliationResult.getResponse().getContentAsString())
            .path("data")
            .path("fileId")
            .asLong();

        mockMvc.perform(get("/admin/reconciliations/results")
                .param("fileId", Long.toString(fileId))
                .header("X-User-Id", "admin-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(4));

        MvcResult auditResult = mockMvc.perform(get("/admin/audit-logs")
                .param("targetType", "PAYMENT")
                .header("X-User-Id", "admin-1"))
            .andExpect(status().isOk())
            .andReturn();

        JsonNode auditBody = objectMapper.readTree(auditResult.getResponse().getContentAsString());
        assertThat(auditBody.path("data").isArray()).isTrue();
        assertThat(auditBody.path("data").size()).isGreaterThan(0);

        mockMvc.perform(get("/admin/settlements")
                .param("merchantId", merchantId)
                .header("X-User-Id", "admin-1"))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.length()").value(1));
    }

    private String createPayment(String merchantId, String orderId, long amount, String idempotencyKey) throws Exception {
        MvcResult result = mockMvc.perform(post("/payments")
                .header("Idempotency-Key", idempotencyKey)
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                    {
                      "merchantId": "%s",
                      "orderId": "%s",
                      "amount": %d,
                      "currency": "KRW",
                      "paymentMethodToken": "tok_%s"
                    }
                    """.formatted(merchantId, orderId, amount, orderId)))
            .andExpect(status().isCreated())
            .andReturn();

        return objectMapper.readTree(result.getResponse().getContentAsString())
            .path("data")
            .path("paymentId")
            .asText();
    }
}

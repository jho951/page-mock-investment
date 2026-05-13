package com.paymentservice.app.domain.payment.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.paymentservice.app.domain.payment.repository.IdempotencyKeyRepository;
import com.paymentservice.app.domain.payment.repository.PaymentEventRepository;
import com.paymentservice.app.domain.payment.repository.PaymentRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PaymentControllerIntegrationTest {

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

    @BeforeEach
    void setUp() {
        paymentEventRepository.deleteAll();
        idempotencyKeyRepository.deleteAll();
        paymentRepository.deleteAll();
    }

    @Test
    void sameIdempotencyKeyAndSameBodyReturnsExistingPayment() throws Exception {
        String request = """
            {
              "merchantId": "merchant_001",
              "orderId": "order_001",
              "amount": 30000,
              "currency": "KRW",
              "paymentMethodToken": "tok_abc123"
            }
            """;

        MvcResult first = mockMvc.perform(post("/payments")
                .header("Idempotency-Key", "pay_20260505_001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andReturn();

        MvcResult second = mockMvc.perform(post("/payments")
                .header("Idempotency-Key", "pay_20260505_001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andExpect(jsonPath("$.success").value(true))
            .andReturn();

        JsonNode firstBody = objectMapper.readTree(first.getResponse().getContentAsString());
        JsonNode secondBody = objectMapper.readTree(second.getResponse().getContentAsString());

        assertThat(secondBody.path("data").path("paymentId").asText())
            .isEqualTo(firstBody.path("data").path("paymentId").asText());
        assertThat(paymentRepository.count()).isEqualTo(1L);
    }

    @Test
    void sameIdempotencyKeyAndDifferentBodyReturnsConflict() throws Exception {
        String firstRequest = """
            {
              "merchantId": "merchant_001",
              "orderId": "order_001",
              "amount": 30000,
              "currency": "KRW",
              "paymentMethodToken": "tok_abc123"
            }
            """;

        String secondRequest = """
            {
              "merchantId": "merchant_001",
              "orderId": "order_001",
              "amount": 31000,
              "currency": "KRW",
              "paymentMethodToken": "tok_abc123"
            }
            """;

        mockMvc.perform(post("/payments")
                .header("Idempotency-Key", "pay_20260505_001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(firstRequest))
            .andExpect(status().isCreated());

        mockMvc.perform(post("/payments")
                .header("Idempotency-Key", "pay_20260505_001")
                .contentType(MediaType.APPLICATION_JSON)
                .content(secondRequest))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.success").value(false))
            .andExpect(jsonPath("$.code").value(7402));
    }

    @Test
    void captureThenRefundFlowTransitionsState() throws Exception {
        String request = """
            {
              "merchantId": "merchant_002",
              "orderId": "order_002",
              "amount": 45000,
              "currency": "KRW",
              "paymentMethodToken": "tok_xyz789"
            }
            """;

        MvcResult createResult = mockMvc.perform(post("/payments")
                .header("Idempotency-Key", "pay_20260505_002")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andReturn();

        String paymentId = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .path("data")
            .path("paymentId")
            .asText();

        mockMvc.perform(post("/payments/{paymentId}/capture", paymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("CAPTURED"));

        mockMvc.perform(post("/payments/{paymentId}/refunds", paymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("REFUNDED"));

        mockMvc.perform(get("/payments/{paymentId}", paymentId))
            .andExpect(status().isOk())
            .andExpect(jsonPath("$.data.status").value("REFUNDED"));
    }

    @Test
    void cancelAfterCaptureReturnsConflict() throws Exception {
        String request = """
            {
              "merchantId": "merchant_003",
              "orderId": "order_003",
              "amount": 55000,
              "currency": "KRW",
              "paymentMethodToken": "tok_cancel_conflict"
            }
            """;

        MvcResult createResult = mockMvc.perform(post("/payments")
                .header("Idempotency-Key", "pay_20260505_003")
                .contentType(MediaType.APPLICATION_JSON)
                .content(request))
            .andExpect(status().isCreated())
            .andReturn();

        String paymentId = objectMapper.readTree(createResult.getResponse().getContentAsString())
            .path("data")
            .path("paymentId")
            .asText();

        mockMvc.perform(post("/payments/{paymentId}/capture", paymentId))
            .andExpect(status().isOk());

        mockMvc.perform(post("/payments/{paymentId}/cancel", paymentId))
            .andExpect(status().isConflict())
            .andExpect(jsonPath("$.code").value(7403));
    }
}

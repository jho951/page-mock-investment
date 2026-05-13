package com.paymentservice.app.domain.settlement.controller;

import com.paymentservice.app.domain.settlement.dto.SettlementBatchResponse;
import com.paymentservice.app.domain.settlement.dto.SettlementResponse;
import com.paymentservice.app.domain.settlement.service.SettlementService;
import com.paymentservice.common.base.constant.SuccessCode;
import com.paymentservice.common.base.dto.GlobalResponse;
import java.time.LocalDate;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/settlements")
public class SettlementController {

    private final SettlementService settlementService;

    public SettlementController(SettlementService settlementService) {
        this.settlementService = settlementService;
    }

    @PostMapping("/daily")
    public ResponseEntity<GlobalResponse<SettlementBatchResponse>> createDailySettlements(
        @RequestParam(required = false) LocalDate settlementDate
    ) {
        return GlobalResponse.success(
            SuccessCode.SETTLEMENT_DAILY_CREATE_SUCCESS,
            settlementService.createDailySettlements(settlementDate)
        );
    }

    @GetMapping
    public ResponseEntity<GlobalResponse<List<SettlementResponse>>> getSettlements(
        @RequestParam(required = false) String merchantId,
        @RequestParam(required = false) LocalDate settlementDate
    ) {
        return GlobalResponse.success(
            SuccessCode.SETTLEMENT_LIST_SUCCESS,
            settlementService.getSettlements(merchantId, settlementDate)
        );
    }
}

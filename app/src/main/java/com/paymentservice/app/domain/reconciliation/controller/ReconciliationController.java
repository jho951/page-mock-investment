package com.paymentservice.app.domain.reconciliation.controller;

import com.paymentservice.app.domain.reconciliation.dto.ReconciliationFileResponse;
import com.paymentservice.app.domain.reconciliation.service.ReconciliationService;
import com.paymentservice.common.base.constant.SuccessCode;
import com.paymentservice.common.base.dto.GlobalResponse;
import java.time.LocalDate;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/reconciliations")
public class ReconciliationController {

    private final ReconciliationService reconciliationService;

    public ReconciliationController(ReconciliationService reconciliationService) {
        this.reconciliationService = reconciliationService;
    }

    @PostMapping("/files")
    public ResponseEntity<GlobalResponse<ReconciliationFileResponse>> upload(
        @RequestParam MultipartFile file,
        @RequestParam LocalDate businessDate
    ) {
        return GlobalResponse.success(
            SuccessCode.RECONCILIATION_FILE_UPLOAD_SUCCESS,
            reconciliationService.uploadAndCompare(file, businessDate)
        );
    }
}

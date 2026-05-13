package com.paymentservice.common.base.constant;

/** payment-service 성공 응답 메타정보를 정의합니다. */
public enum SuccessCode {
    PAYMENT_CREATE_SUCCESS(201, 3400, "결제 생성 성공"),
    PAYMENT_GET_SUCCESS(200, 3401, "결제 조회 성공"),
    PAYMENT_LIST_SUCCESS(200, 3402, "결제 목록 조회 성공"),
    PAYMENT_CAPTURE_SUCCESS(200, 3403, "결제 캡처 성공"),
    PAYMENT_CANCEL_SUCCESS(200, 3404, "결제 취소 성공"),
    PAYMENT_REFUND_SUCCESS(200, 3405, "결제 환불 성공"),

    LEDGER_ENTRY_LIST_SUCCESS(200, 3410, "원장 조회 성공"),

    SETTLEMENT_DAILY_CREATE_SUCCESS(201, 3420, "일별 정산 생성 성공"),
    SETTLEMENT_LIST_SUCCESS(200, 3421, "정산 목록 조회 성공"),

    RECONCILIATION_FILE_UPLOAD_SUCCESS(201, 3430, "대사 파일 업로드 성공"),
    RECONCILIATION_RESULT_LIST_SUCCESS(200, 3431, "대사 결과 조회 성공"),

    AUDIT_LOG_LIST_SUCCESS(200, 3440, "감사 로그 조회 성공");

    private final int httpStatus;
    private final int code;
    private final String message;

    SuccessCode(int httpStatus, int code, String message) {
        this.httpStatus = httpStatus;
        this.code = code;
        this.message = message;
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }
}

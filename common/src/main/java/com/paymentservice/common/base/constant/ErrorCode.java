package com.paymentservice.common.base.constant;

/** payment-service 전반에서 사용하는 표준 에러 코드를 정의합니다. */
public enum ErrorCode {

    BAD_REQUEST(400, 7000, "잘못된 요청입니다."),
    VALIDATION_ERROR(400, 7001, "요청 필드 유효성 검사에 실패했습니다."),
    METHOD_NOT_ALLOWED(405, 7002, "허용되지 않은 HTTP 메서드입니다."),
    UNAUTHORIZED(401, 7003, "인증이 필요합니다."),
    FORBIDDEN(403, 7004, "접근 권한이 없습니다."),
    NOT_FOUND(404, 7005, "리소스를 찾을 수 없습니다."),
    CONFLICT(409, 7006, "요청 충돌이 발생했습니다."),
    INTERNAL_SERVER_ERROR(500, 7099, "서버 오류가 발생했습니다."),

    PAYMENT_NOT_FOUND(404, 7400, "결제를 찾을 수 없습니다."),
    IDEMPOTENCY_KEY_REQUIRED(400, 7401, "Idempotency-Key 헤더가 필요합니다."),
    IDEMPOTENCY_MISMATCH(409, 7402, "같은 Idempotency-Key에 다른 요청 본문을 사용할 수 없습니다."),
    INVALID_PAYMENT_STATE(409, 7403, "현재 결제 상태에서는 요청한 작업을 수행할 수 없습니다."),
    INVALID_PAYMENT_AMOUNT(400, 7404, "결제 금액은 0보다 커야 합니다."),

    SETTLEMENT_NOT_FOUND(404, 7500, "정산 정보를 찾을 수 없습니다."),
    INVALID_SETTLEMENT_DATE(400, 7501, "정산 기준 일자가 올바르지 않습니다."),

    RECONCILIATION_FILE_REQUIRED(400, 7600, "대사 파일이 필요합니다."),
    RECONCILIATION_FILE_INVALID(400, 7601, "대사 파일 형식이 올바르지 않습니다."),
    RECONCILIATION_FILE_NOT_FOUND(404, 7602, "대사 파일을 찾을 수 없습니다.");

    private final int httpStatus;
    private final int code;
    private final String message;

    ErrorCode(int httpStatus, int code, String message) {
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

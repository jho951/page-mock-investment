package com.paymentservice.common.base.dto;

import com.paymentservice.common.base.constant.ErrorCode;
import com.paymentservice.common.base.constant.SuccessCode;
import org.springframework.http.ResponseEntity;

/**
 * API 응답 바디를 공통 형식으로 감싸는 래퍼입니다.
 *
 * @param <T> 응답 데이터 타입
 */
public final class GlobalResponse<T> {

    private final int httpStatus;
    private final boolean success;
    private final int code;
    private final String message;
    private final T data;

    private GlobalResponse(int httpStatus, boolean success, int code, String message, T data) {
        if (message == null) {
            throw new IllegalArgumentException("message must not be null");
        }
        this.httpStatus = httpStatus;
        this.success = success;
        this.code = code;
        this.message = message;
        this.data = data;
    }

    public static <T> GlobalResponse<T> ok(SuccessCode successCode, T data) {
        if (successCode == null) {
            throw new IllegalArgumentException("successCode must not be null");
        }
        return new GlobalResponse<>(
            successCode.getHttpStatus(),
            true,
            successCode.getCode(),
            successCode.getMessage(),
            data
        );
    }

    public static <T> ResponseEntity<GlobalResponse<T>> success(SuccessCode successCode, T data) {
        return ResponseEntity.status(successCode.getHttpStatus()).body(ok(successCode, data));
    }

    public static GlobalResponse<Void> fail(ErrorCode errorCode) {
        return fail(errorCode, errorCode.getMessage(), null);
    }

    public static GlobalResponse<Void> fail(ErrorCode errorCode, String message) {
        return fail(errorCode, message, null);
    }

    public static <T> GlobalResponse<T> fail(ErrorCode errorCode, String message, T data) {
        if (errorCode == null) {
            throw new IllegalArgumentException("errorCode must not be null");
        }
        return new GlobalResponse<>(
            errorCode.getHttpStatus(),
            false,
            errorCode.getCode(),
            message,
            data
        );
    }

    public int getHttpStatus() {
        return httpStatus;
    }

    public boolean isSuccess() {
        return success;
    }

    public int getCode() {
        return code;
    }

    public String getMessage() {
        return message;
    }

    public T getData() {
        return data;
    }
}

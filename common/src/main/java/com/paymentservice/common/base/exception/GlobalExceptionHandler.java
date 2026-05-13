package com.paymentservice.common.base.exception;

import com.paymentservice.common.base.constant.ErrorCode;
import com.paymentservice.common.base.dto.GlobalResponse;
import java.util.List;
import java.util.Map;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authorization.AuthorizationDeniedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingRequestHeaderException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

/** API 전역 예외를 공통 응답 형식으로 변환합니다. */
@RestControllerAdvice(basePackages = "com.paymentservice.app")
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ResponseEntity<GlobalResponse<Void>> handleBusinessException(BusinessException exception) {
        ErrorCode errorCode = exception.getErrorCode();
        return ResponseEntity
            .status(errorCode.getHttpStatus())
            .body(GlobalResponse.fail(errorCode, exception.getMessage()));
    }

    @ExceptionHandler({AccessDeniedException.class, AuthorizationDeniedException.class})
    public ResponseEntity<GlobalResponse<Void>> handleAccessDeniedException(Exception exception) {
        ErrorCode errorCode = ErrorCode.FORBIDDEN;
        return ResponseEntity.status(errorCode.getHttpStatus()).body(GlobalResponse.fail(errorCode));
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<GlobalResponse<Map<String, Object>>> handleMethodArgumentNotValidException(
        MethodArgumentNotValidException exception
    ) {
        ErrorCode errorCode = ErrorCode.VALIDATION_ERROR;
        List<Map<String, String>> fieldErrors = exception.getBindingResult().getFieldErrors().stream()
            .map(fieldError -> Map.of(
                "field", fieldError.getField(),
                "reason", fieldError.getDefaultMessage() == null ? "invalid" : fieldError.getDefaultMessage()
            ))
            .toList();
        Map<String, Object> data = Map.of("fieldErrors", fieldErrors);
        return ResponseEntity
            .status(errorCode.getHttpStatus())
            .body(GlobalResponse.fail(errorCode, errorCode.getMessage(), data));
    }

    @ExceptionHandler({
        HttpMessageNotReadableException.class,
        MissingRequestHeaderException.class,
        IllegalArgumentException.class
    })
    public ResponseEntity<GlobalResponse<Void>> handleBadRequestException(Exception exception) {
        ErrorCode errorCode = ErrorCode.BAD_REQUEST;
        return ResponseEntity.status(errorCode.getHttpStatus()).body(GlobalResponse.fail(errorCode));
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<GlobalResponse<Void>> handleMethodNotSupportedException(
        HttpRequestMethodNotSupportedException exception
    ) {
        ErrorCode errorCode = ErrorCode.METHOD_NOT_ALLOWED;
        return ResponseEntity.status(errorCode.getHttpStatus()).body(GlobalResponse.fail(errorCode));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<GlobalResponse<Void>> handleException(Exception exception) {
        ErrorCode errorCode = ErrorCode.INTERNAL_SERVER_ERROR;
        return ResponseEntity.status(errorCode.getHttpStatus()).body(GlobalResponse.fail(errorCode));
    }
}

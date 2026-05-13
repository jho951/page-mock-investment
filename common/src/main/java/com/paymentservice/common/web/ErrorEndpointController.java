package com.paymentservice.common.web;

import com.paymentservice.common.base.constant.ErrorCode;
import com.paymentservice.common.base.dto.GlobalResponse;
import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 서블릿 컨테이너가 `/error`로 전달한 에러 요청을 공통 envelope로 변환합니다. */
@RestController
public class ErrorEndpointController implements ErrorController {

    @RequestMapping(value = "/error", produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<GlobalResponse<Void>> error(HttpServletRequest request) {
        HttpStatus status = resolveStatus(request);
        ErrorCode errorCode = resolveErrorCode(status);
        String message = resolveMessage(request, status, errorCode);
        return ResponseEntity.status(status).body(GlobalResponse.fail(errorCode, message));
    }

    private HttpStatus resolveStatus(HttpServletRequest request) {
        Object statusCode = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int rawStatus = statusCode instanceof Integer code ? code : 500;
        HttpStatus status = HttpStatus.resolve(rawStatus);
        return status == null ? HttpStatus.INTERNAL_SERVER_ERROR : status;
    }

    private ErrorCode resolveErrorCode(HttpStatus status) {
        return switch (status) {
            case BAD_REQUEST -> ErrorCode.BAD_REQUEST;
            case UNAUTHORIZED -> ErrorCode.UNAUTHORIZED;
            case FORBIDDEN -> ErrorCode.FORBIDDEN;
            case NOT_FOUND -> ErrorCode.NOT_FOUND;
            case METHOD_NOT_ALLOWED -> ErrorCode.METHOD_NOT_ALLOWED;
            case CONFLICT -> ErrorCode.CONFLICT;
            default -> ErrorCode.INTERNAL_SERVER_ERROR;
        };
    }

    private String resolveMessage(HttpServletRequest request, HttpStatus status, ErrorCode errorCode) {
        Object raw = request.getAttribute(RequestDispatcher.ERROR_MESSAGE);
        if (raw instanceof String message && !message.isBlank()) {
            return message;
        }
        return status == HttpStatus.INTERNAL_SERVER_ERROR ? errorCode.getMessage() : status.getReasonPhrase();
    }
}

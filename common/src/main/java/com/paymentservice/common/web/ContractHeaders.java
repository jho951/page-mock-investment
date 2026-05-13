package com.paymentservice.common.web;

/** 서비스 간 공통 header 이름입니다. */
public final class ContractHeaders {

    public static final String REQUEST_ID = "X-Request-Id";
    public static final String CORRELATION_ID = "X-Correlation-Id";
    public static final String USER_ID = "X-User-Id";

    private ContractHeaders() {
    }
}

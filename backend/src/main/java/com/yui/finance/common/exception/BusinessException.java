package com.yui.finance.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Base runtime exception for domain and business-rule violations mapped cleanly to HTTP responses.
 */
public class BusinessException extends RuntimeException {

    private final HttpStatus status;
    private final String errorCode;

    public BusinessException(HttpStatus status, String errorCode, String message) {
        super(message);
        this.status = status;
        this.errorCode = errorCode;
    }

    public HttpStatus getStatus() {
        return status;
    }

    public String getErrorCode() {
        return errorCode;
    }
}

package com.yui.finance.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when an authenticated user attempts to access or modify another customer's resource.
 */
public class AccessDeniedBusinessException extends BusinessException {

    public AccessDeniedBusinessException(String message) {
        super(HttpStatus.FORBIDDEN, "FORBIDDEN_RESOURCE", message);
    }
}

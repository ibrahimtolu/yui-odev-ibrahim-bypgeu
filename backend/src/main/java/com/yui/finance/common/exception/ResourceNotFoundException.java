package com.yui.finance.common.exception;

import org.springframework.http.HttpStatus;

/**
 * Exception thrown when a requested domain entity does not exist.
 */
public class ResourceNotFoundException extends BusinessException {

    public ResourceNotFoundException(String message) {
        super(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message);
    }
}

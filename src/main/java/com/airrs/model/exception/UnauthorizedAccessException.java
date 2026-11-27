package com.airrs.model.exception;

/**
 * Explains why a staff member is not allowed to perform an operation.
 */
public class UnauthorizedAccessException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public UnauthorizedAccessException(String message) {
        super(message);
    }
}

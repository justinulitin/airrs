package com.airrs.model.exception;

/**
 * Explains why a report operation or report value cannot be accepted.
 */
public class InvalidReportException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public InvalidReportException(String message) {
        super(message);
    }
}

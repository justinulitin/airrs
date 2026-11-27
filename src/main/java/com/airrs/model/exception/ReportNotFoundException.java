package com.airrs.model.exception;

/**
 * Signals that a requested report identifier has no matching report.
 */
public class ReportNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public ReportNotFoundException(String reportId) {
        super("Report not found: " + requireReportId(reportId));
    }

    private static String requireReportId(String reportId) {
        if (reportId == null || reportId.isBlank()) {
            throw new IllegalArgumentException("Report ID must not be blank.");
        }
        return reportId;
    }
}

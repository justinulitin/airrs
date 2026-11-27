package com.airrs.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Shares report details with the assigned authority without exposing tracking hashes or reporter identity.
 */
public record AuthorityReportView(
        String reportId,
        ReportType reportType,
        String category,
        String description,
        String place,
        LocalDateTime createdAt,
        Status status,
        ThreatLevel threatLevel,
        List<String> threatExplanation,
        List<PublicNote> publicNotes,
        int corroborations,
        int flagCount,
        int recurrenceCount,
        String offenderNotes) {

    public AuthorityReportView {
        reportId = requireText(reportId, "Report ID");
        Objects.requireNonNull(reportType, "Report type must not be null.");
        category = requireText(category, "Category");
        description = requireText(description, "Description");
        place = requireText(place, "Place");
        Objects.requireNonNull(createdAt, "Creation time must not be null.");
        Objects.requireNonNull(status, "Status must not be null.");
        Objects.requireNonNull(threatLevel, "Threat level must not be null.");
        threatExplanation = List.copyOf(threatExplanation);
        publicNotes = List.copyOf(publicNotes);
        offenderNotes = offenderNotes == null ? "" : offenderNotes;
        if (corroborations < 0 || flagCount < 0 || recurrenceCount < 0) {
            throw new IllegalArgumentException("Authority report counts must not be negative.");
        }
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

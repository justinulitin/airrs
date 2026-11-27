package com.airrs.model;

import java.time.LocalDateTime;
import java.util.Objects;

import com.airrs.model.exception.UnauthorizedAccessException;

/**
 * Represents interpersonal safety incidents and assigns scores based on incident severity.
 */
public class IncidentReport extends Report {

    private final IncidentCategory category;
    private final String offenderNotes;

    public IncidentReport(
            String reportId,
            String codeHash,
            String description,
            String place,
            LocalDateTime createdAt,
            IncidentCategory category,
            String offenderNotes) {
        super(reportId, codeHash, description, place, createdAt);
        this.category = Objects.requireNonNull(category, "Incident category must not be null.");
        this.offenderNotes = offenderNotes == null ? "" : offenderNotes.trim();
    }

    @Override
    public int getBaseScore() {
        return switch (category) {
            case HARASSMENT, OTHER -> 1;
            case STALKING -> 2;
            case ASSAULT, THREAT -> 3;
        };
    }

    @Override
    public ReportType getReportType() {
        return ReportType.INCIDENT;
    }

    @Override
    protected String getPublicCategory() {
        return category.name();
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public String getOffenderNotes(Authority authority) {
        Authority requester = Objects.requireNonNull(authority, "Authority must not be null.");
        if (!requester.hasPermission("view_offender_notes")) {
            throw new UnauthorizedAccessException("Only an authenticated authority can view offender notes.");
        }
        return offenderNotes;
    }
}

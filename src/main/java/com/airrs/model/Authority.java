package com.airrs.model;

import java.util.Locale;
import java.util.Objects;

/**
 * Represents an authorized responder who reviews reports for an assigned area.
 */
public class Authority extends User {

    private final String agency;
    private final String jurisdiction;

    public Authority(
            String userId,
            String username,
            String passwordHash,
            String agency,
            String jurisdiction) {
        super(userId, username, passwordHash, Role.AUTHORITY);
        this.agency = requireText(agency, "Agency");
        this.jurisdiction = requireText(jurisdiction, "Jurisdiction");
    }

    @Override
    public boolean hasPermission(String action) {
        if (!isAuthenticated() || action == null) {
            return false;
        }
        return switch (action.trim().toLowerCase(Locale.ROOT)) {
            case "review_report", "update_status", "override_threat_level",
                    "add_public_note", "view_offender_notes" -> true;
            default -> false;
        };
    }

    public void reviewReport(Report report) {
        requirePermission("review_report");
        Objects.requireNonNull(report, "Report must not be null.")
                .changeStatus(Status.UNDER_REVIEW);
    }

    public void updateStatus(Report report, Status status) {
        requirePermission("update_status");
        Objects.requireNonNull(report, "Report must not be null.")
                .changeStatus(Objects.requireNonNull(status, "Status must not be null."));
    }

    public void overrideThreatLevel(Report report, ThreatLevel threatLevel, String reason) {
        requirePermission("override_threat_level");
        Objects.requireNonNull(report, "Report must not be null.")
                .overrideThreatLevel(threatLevel, reason);
    }

    public void addPublicNote(Report report, String note) {
        requirePermission("add_public_note");
        Objects.requireNonNull(report, "Report must not be null.").addPublicNote(note);
    }

    public String getAgency() {
        return agency;
    }

    public String getJurisdiction() {
        return jurisdiction;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

package com.airrs.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * Groups related incidents in one place and category so recurrence can be summarized.
 */
public class IncidentCluster {

    private final String place;
    private final IncidentCategory category;
    private final List<Report> reports;
    private final LocalDateTime firstSeen;
    private final LocalDateTime lastSeen;
    private final String summary;

    public IncidentCluster(
            String place,
            IncidentCategory category,
            List<Report> reports,
            LocalDateTime firstSeen,
            LocalDateTime lastSeen,
            String summary) {
        this.place = requireText(place, "Place");
        this.category = Objects.requireNonNull(category, "Incident category must not be null.");
        this.reports = List.copyOf(reports);
        if (this.reports.isEmpty()) {
            throw new IllegalArgumentException("Incident cluster must contain at least one report.");
        }
        for (Report report : this.reports) {
            if (!(report instanceof IncidentReport incident)
                    || !this.place.equals(incident.getPlace())
                    || this.category != incident.getCategory()) {
                throw new IllegalArgumentException(
                        "Every clustered report must match the cluster place and incident category.");
            }
        }
        this.firstSeen = Objects.requireNonNull(firstSeen, "First-seen time must not be null.");
        this.lastSeen = Objects.requireNonNull(lastSeen, "Last-seen time must not be null.");
        if (firstSeen.isAfter(lastSeen)) {
            throw new IllegalArgumentException("First-seen time must not be after last-seen time.");
        }
        this.summary = requireText(summary, "Summary");
    }

    public String getPlace() {
        return place;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public List<Report> getReports() {
        return reports;
    }

    public LocalDateTime getFirstSeen() {
        return firstSeen;
    }

    public LocalDateTime getLastSeen() {
        return lastSeen;
    }

    public String getSummary() {
        return summary;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

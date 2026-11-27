package com.airrs.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Records a recurring incident cluster for authorities without exposing reporter identity.
 */
public final class RecurrenceAlert {

    private final String alertId;
    private final String place;
    private final IncidentCategory category;
    private final int count;
    private final LocalDateTime windowStart;
    private final LocalDateTime windowEnd;
    private final String summary;
    private final LocalDateTime createdAt;
    private final boolean acknowledged;

    public RecurrenceAlert(
            String alertId,
            String place,
            IncidentCategory category,
            int count,
            LocalDateTime windowStart,
            LocalDateTime windowEnd,
            String summary,
            LocalDateTime createdAt,
            boolean acknowledged) {
        this.alertId = requireText(alertId, "Alert ID");
        this.place = requireText(place, "Alert place");
        this.category = Objects.requireNonNull(category, "Alert category must not be null.");
        if (count < 1) {
            throw new IllegalArgumentException("Alert count must be positive.");
        }
        this.count = count;
        this.windowStart = Objects.requireNonNull(windowStart, "Alert window start must not be null.");
        this.windowEnd = Objects.requireNonNull(windowEnd, "Alert window end must not be null.");
        if (windowStart.isAfter(windowEnd)) {
            throw new IllegalArgumentException("Alert window start must not be after its end.");
        }
        this.summary = requireText(summary, "Alert summary");
        this.createdAt = Objects.requireNonNull(createdAt, "Alert creation time must not be null.");
        this.acknowledged = acknowledged;
    }

    public RecurrenceAlert updateCluster(IncidentCluster cluster, String updatedSummary) {
        Objects.requireNonNull(cluster, "Incident cluster must not be null.");
        if (!place.equals(cluster.getPlace()) || category != cluster.getCategory()) {
            throw new IllegalArgumentException("Updated cluster must match the alert place and category.");
        }
        return new RecurrenceAlert(
                alertId,
                place,
                category,
                cluster.getReports().size(),
                cluster.getFirstSeen(),
                cluster.getLastSeen(),
                updatedSummary,
                createdAt,
                acknowledged);
    }

    public RecurrenceAlert withAcknowledged(boolean value) {
        return new RecurrenceAlert(
                alertId, place, category, count, windowStart, windowEnd, summary, createdAt, value);
    }

    public String getAlertId() {
        return alertId;
    }

    public String getPlace() {
        return place;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public int getCount() {
        return count;
    }

    public LocalDateTime getWindowStart() {
        return windowStart;
    }

    public LocalDateTime getWindowEnd() {
        return windowEnd;
    }

    public String getSummary() {
        return summary;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isAcknowledged() {
        return acknowledged;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

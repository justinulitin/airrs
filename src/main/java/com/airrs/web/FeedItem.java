package com.airrs.web;

import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Objects;

import com.airrs.model.PublicReportView;

/**
 * Adds a human-readable age to a privacy-safe report view for the public feed.
 */
public record FeedItem(PublicReportView report, String timeAgo) {

    public FeedItem {
        Objects.requireNonNull(report, "Public report must not be null.");
        if (timeAgo == null || timeAgo.isBlank()) {
            throw new IllegalArgumentException("Feed item age must not be blank.");
        }
    }

    public static FeedItem from(PublicReportView report, LocalDateTime now) {
        Objects.requireNonNull(report, "Public report must not be null.");
        Objects.requireNonNull(now, "Current time must not be null.");
        Duration age = Duration.between(report.createdAt(), now);
        if (age.isNegative() || age.toMinutes() < 1) {
            return new FeedItem(report, "Just now");
        }
        if (age.toHours() < 1) {
            return new FeedItem(report, age.toMinutes() + " min ago");
        }
        if (age.toDays() < 1) {
            return new FeedItem(report, age.toHours() + " hr ago");
        }
        return new FeedItem(report, age.toDays() + (age.toDays() == 1 ? " day ago" : " days ago"));
    }
}

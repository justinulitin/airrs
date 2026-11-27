package com.airrs.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Provides admins only the flagged content and minimum context needed to moderate it.
 */
public record FlaggedPostView(
        String targetId,
        ModeratedContentType targetType,
        String category,
        String text,
        String place,
        LocalDateTime createdAt,
        int flagCount) {

    public FlaggedPostView {
        targetId = requireText(targetId, "Content ID");
        Objects.requireNonNull(targetType, "Content type must not be null.");
        category = requireText(category, "Content category");
        text = requireText(text, "Content text");
        place = requireText(place, "Content place");
        Objects.requireNonNull(createdAt, "Content time must not be null.");
        if (flagCount < 1) {
            throw new IllegalArgumentException("Only flagged content can enter the moderation queue.");
        }
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

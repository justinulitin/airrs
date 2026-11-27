package com.airrs.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Keeps a durable, staff-only record of why flagged content was kept or removed.
 */
public record ModerationDecision(
        String decisionId,
        String targetId,
        ModeratedContentType targetType,
        ModerationAction action,
        String reason,
        String moderatorId,
        LocalDateTime createdAt) {

    public ModerationDecision {
        decisionId = requireText(decisionId, "Decision ID");
        targetId = requireText(targetId, "Moderated content ID");
        Objects.requireNonNull(targetType, "Moderated content type must not be null.");
        Objects.requireNonNull(action, "Moderation action must not be null.");
        reason = requireText(reason, "Moderation reason");
        moderatorId = requireText(moderatorId, "Moderator ID");
        Objects.requireNonNull(createdAt, "Decision time must not be null.");
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

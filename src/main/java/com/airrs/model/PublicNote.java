package com.airrs.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents an authority update that is safe to show to the reporter with its publication time.
 */
public record PublicNote(String text, LocalDateTime createdAt) {

    public PublicNote {
        if (text == null || text.isBlank()) {
            throw new IllegalArgumentException("Public note text must not be blank.");
        }
        text = text.trim();
        Objects.requireNonNull(createdAt, "Public note time must not be null.");
    }
}

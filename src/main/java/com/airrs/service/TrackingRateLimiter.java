package com.airrs.service;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import jakarta.servlet.http.HttpSession;

import org.springframework.stereotype.Service;

/**
 * Limits code lookups using only anonymous session timestamps, never reporter identifiers.
 */
@Service
public class TrackingRateLimiter {

    static final String ATTEMPTS_ATTRIBUTE = "airrsTrackingAttemptTimes";
    private static final long WINDOW_MILLIS = 10 * 60 * 1000;
    private static final int MAX_ATTEMPTS = 10;

    public boolean tryAcquire(HttpSession session) {
        if (session == null) {
            throw new IllegalArgumentException("Tracking attempts require an anonymous session.");
        }
        synchronized (session) {
            long now = Instant.now().toEpochMilli();
            long cutoff = now - WINDOW_MILLIS;
            List<Long> attempts = recentAttempts(session.getAttribute(ATTEMPTS_ATTRIBUTE), cutoff);
            if (attempts.size() >= MAX_ATTEMPTS) {
                session.setAttribute(ATTEMPTS_ATTRIBUTE, List.copyOf(attempts));
                return false;
            }
            attempts.add(now);
            session.setAttribute(ATTEMPTS_ATTRIBUTE, List.copyOf(attempts));
            return true;
        }
    }

    private static List<Long> recentAttempts(Object storedAttempts, long cutoff) {
        List<Long> attempts = new ArrayList<>();
        if (storedAttempts instanceof List<?> values) {
            for (Object value : values) {
                if (value instanceof Long timestamp && timestamp > cutoff) {
                    attempts.add(timestamp);
                }
            }
        }
        return attempts;
    }
}

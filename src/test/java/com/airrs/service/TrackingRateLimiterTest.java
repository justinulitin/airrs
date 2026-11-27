package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpSession;

/**
 * Ensures tracking lookups are bounded per anonymous browser session and old attempts expire.
 */
class TrackingRateLimiterTest {

    private final TrackingRateLimiter rateLimiter = new TrackingRateLimiter();

    @Test
    void allowsTenLookupsThenLimitsUntilAnAttemptExpires() {
        MockHttpSession session = new MockHttpSession();

        for (int attempt = 0; attempt < 10; attempt++) {
            assertTrue(rateLimiter.tryAcquire(session));
        }
        assertFalse(rateLimiter.tryAcquire(session));

        session.setAttribute(
                TrackingRateLimiter.ATTEMPTS_ATTRIBUTE,
                List.of(Instant.now().minus(11, ChronoUnit.MINUTES).toEpochMilli()));
        assertTrue(rateLimiter.tryAcquire(session));
    }

    @Test
    void keepsLimitsSeparateForDifferentBrowserSessions() {
        MockHttpSession firstSession = new MockHttpSession();
        MockHttpSession secondSession = new MockHttpSession();

        for (int attempt = 0; attempt < 10; attempt++) {
            rateLimiter.tryAcquire(firstSession);
        }

        assertFalse(rateLimiter.tryAcquire(firstSession));
        assertTrue(rateLimiter.tryAcquire(secondSession));
    }
}

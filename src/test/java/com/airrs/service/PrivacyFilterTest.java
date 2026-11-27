package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

/**
 * Checks public report text redacts names, Philippine phone numbers, and email addresses.
 */
class PrivacyFilterTest {

    private final PrivacyFilter privacyFilter = new PrivacyFilter();

    @Test
    void masksHonorificAndNamedPeople() {
        assertEquals(
                "I spoke with Mr. [hidden] and the person named [hidden].",
                privacyFilter.sanitize("I spoke with Mr. John Smith and the person named Jane Doe."));
    }

    @Test
    void masksPhilippineMobileLandlineAndEmail() {
        String text = "Call 0919 777 7377, 02-8123-4567, or jane@example.org.";
        assertEquals("Call [hidden], [hidden], or [hidden].", privacyFilter.sanitize(text));
        assertEquals("[hidden]", privacyFilter.sanitize("+63 919 777 7377"));
    }

    @Test
    void masksIpAddressesWithoutChangingTimes() {
        assertEquals(
                "From [hidden] and [hidden], noted at 12:30.",
                privacyFilter.sanitize("From 192.168.1.10 and 2001:db8::1, noted at 12:30."));
    }
}

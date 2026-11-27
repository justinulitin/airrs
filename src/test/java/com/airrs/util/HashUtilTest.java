package com.airrs.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/**
 * Verifies tracking codes are anonymous, recognizable, and consistently hashed.
 */
class HashUtilTest {

    @Test
    void hashesWithSha256AndGeneratesUnambiguousTrackingCodes() {
        assertEquals(
                "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
                HashUtil.sha256("abc"));
        assertTrue(HashUtil.generateTrackingCode()
                .matches("JD-[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{4}-[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{4}"));
    }
}

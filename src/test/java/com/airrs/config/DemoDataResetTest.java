package com.airrs.config;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

/**
 * Confirms local demo data is removed only when the explicit command-line flag is supplied.
 */
class DemoDataResetTest {

    @TempDir
    Path tempDir;

    @Test
    void preservesDataWithoutFlagAndRemovesItWithResetFlag() throws Exception {
        Path dataFile = tempDir.resolve("airrs-data.json");
        Files.writeString(dataFile, "{}");

        assertFalse(DemoDataReset.resetIfRequested(new String[0], dataFile));
        assertTrue(Files.exists(dataFile));

        assertTrue(DemoDataReset.resetIfRequested(new String[] {"--reset-demo"}, dataFile));
        assertFalse(Files.exists(dataFile));
    }
}

package com.airrs.config;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Objects;

/**
 * Removes the local AIRRS JSON file before startup only when the explicit reset flag is supplied.
 */
public final class DemoDataReset {

    private DemoDataReset() {
    }

    public static boolean resetIfRequested(String[] arguments, Path dataFile) {
        Objects.requireNonNull(arguments, "Application arguments must not be null.");
        Path target = Objects.requireNonNull(dataFile, "AIRRS data file path must not be null.");
        if (Arrays.stream(arguments).noneMatch("--reset-demo"::equals)) {
            return false;
        }
        try {
            Files.deleteIfExists(target);
            System.out.println("AIRRS demo data reset requested; local data will be reseeded.");
            return true;
        } catch (IOException exception) {
            throw new IllegalStateException("Could not reset the local AIRRS data file.", exception);
        }
    }
}

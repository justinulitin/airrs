package com.airrs.model;

/**
 * Provides the ordered severity levels used to prioritize a report.
 */
public enum ThreatLevel {
    LOW(1, "Low"),
    MEDIUM(2, "Medium"),
    HIGH(3, "High");

    private final int value;
    private final String label;

    ThreatLevel(int value, String label) {
        this.value = value;
        this.label = label;
    }

    public int getValue() {
        return value;
    }

    public String getLabel() {
        return label;
    }
}

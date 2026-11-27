package com.airrs.model;

/**
 * Names the lifecycle states an AIRRS report can pass through.
 */
public enum Status {
    RECEIVED("Received"),
    UNDER_REVIEW("Under review"),
    ACTION_TAKEN("Action taken"),
    RESOLVED("Resolved"),
    DISMISSED("Dismissed");

    private final String label;

    Status(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}

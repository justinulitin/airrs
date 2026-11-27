package com.airrs.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.airrs.model.ThreatLevel;

/**
 * Requires both an explicit level and a short written justification for authority overrides.
 */
public class ThreatOverrideForm {

    @NotNull(message = "Choose a threat level.")
    private ThreatLevel threatLevel;

    @NotBlank(message = "Give a reason for changing the threat level.")
    @Size(max = 500, message = "The reason must be 500 characters or fewer.")
    private String reason;

    public ThreatLevel getThreatLevel() {
        return threatLevel;
    }

    public void setThreatLevel(ThreatLevel threatLevel) {
        this.threatLevel = threatLevel;
    }

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}

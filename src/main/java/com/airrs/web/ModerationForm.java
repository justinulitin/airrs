package com.airrs.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Requires a concise, recorded reason before an administrator removes flagged content.
 */
public class ModerationForm {

    @NotBlank(message = "Give a reason for removing this post.")
    @Size(max = 300, message = "The reason must be 300 characters or fewer.")
    private String reason;

    public String getReason() {
        return reason;
    }

    public void setReason(String reason) {
        this.reason = reason;
    }
}

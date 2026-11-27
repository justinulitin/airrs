package com.airrs.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Binds the one-time tracking code entered by a reporter without retaining it after lookup.
 */
public class TrackingForm {

    @NotBlank(message = "Enter the tracking code shown after submitting your report.")
    @Size(max = 32, message = "Enter the tracking code shown after submitting your report.")
    private String trackingCode;

    public String getTrackingCode() {
        return trackingCode;
    }

    public void setTrackingCode(String trackingCode) {
        this.trackingCode = trackingCode;
    }
}

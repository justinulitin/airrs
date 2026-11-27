package com.airrs.web;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.ReportType;

/**
 * Binds and validates only the non-identifying fields needed to create an anonymous report.
 */
public class ReportSubmissionForm {

    @NotNull(message = "Choose whether this is an incident or a hazard.")
    private ReportType reportType;

    private IncidentCategory category;
    private HazardType hazardType;

    @NotBlank(message = "Choose a place from the list.")
    private String place;

    @NotBlank(message = "Write a description of what happened.")
    @Size(min = 20, max = 1000, message = "Report description must contain 20 to 1000 characters.")
    private String description;

    @AssertTrue(message = "Choose a category or hazard type that matches the report type.")
    public boolean isSelectionValid() {
        if (reportType == null) {
            return true;
        }
        return reportType == ReportType.INCIDENT ? category != null : hazardType != null;
    }

    public ReportType getReportType() {
        return reportType;
    }

    public void setReportType(ReportType reportType) {
        this.reportType = reportType;
    }

    public IncidentCategory getCategory() {
        return category;
    }

    public void setCategory(IncidentCategory category) {
        this.category = category;
    }

    public HazardType getHazardType() {
        return hazardType;
    }

    public void setHazardType(HazardType hazardType) {
        this.hazardType = hazardType;
    }

    public String getPlace() {
        return place;
    }

    public void setPlace(String place) {
        this.place = place;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description;
    }
}

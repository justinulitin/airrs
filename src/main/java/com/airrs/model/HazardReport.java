package com.airrs.model;

import java.time.LocalDateTime;
import java.util.Objects;

/**
 * Represents location or facility hazards that generally receive lower threat scores.
 */
public class HazardReport extends Report {

    private final HazardType hazardType;

    public HazardReport(
            String reportId,
            String codeHash,
            String description,
            String place,
            LocalDateTime createdAt,
            HazardType hazardType) {
        super(reportId, codeHash, description, place, createdAt);
        this.hazardType = Objects.requireNonNull(hazardType, "Hazard type must not be null.");
    }

    @Override
    public int getBaseScore() {
        return switch (hazardType) {
            case UNLIT_PATH, UNMONITORED_AREA, BROKEN_FACILITY, OTHER -> 1;
        };
    }

    @Override
    public ReportType getReportType() {
        return ReportType.HAZARD;
    }

    @Override
    protected String getPublicCategory() {
        return hazardType.name();
    }

    public HazardType getHazardType() {
        return hazardType;
    }
}

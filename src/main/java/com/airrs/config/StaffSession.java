package com.airrs.config;

/**
 * Names the minimal staff session fields and request attribute used by protected staff routes.
 */
public final class StaffSession {

    public static final String USER_ID = "airrsStaffUserId";
    public static final String ROLE = "airrsStaffRole";
    public static final String AUTHENTICATED_USER = "airrsAuthenticatedStaffUser";

    private StaffSession() {
    }
}

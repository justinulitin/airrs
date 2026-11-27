package com.airrs.model;

import java.util.List;
import java.util.Locale;

import com.airrs.model.exception.InvalidReportException;

/**
 * Keeps reporter-selected locations within named campus and barangay areas, without collecting GPS data.
 */
public final class PlaceCatalog {

    private static final List<String> PLACES = List.of(
            "Campus Gate",
            "Campus Library",
            "Library Entrance",
            "Student Center",
            "Main Hall",
            "Classroom Building",
            "Parking Area",
            "Dormitory Area",
            "East Walkway",
            "North Walkway",
            "Covered Court",
            "Cafeteria",
            "Transport Stop",
            "Barangay Streets");

    private PlaceCatalog() {
    }

    public static List<String> getPlaces() {
        return PLACES;
    }

    public static String validate(String place) {
        if (place != null) {
            String normalizedPlace = place.trim().toLowerCase(Locale.ROOT);
            for (String catalogPlace : PLACES) {
                if (catalogPlace.toLowerCase(Locale.ROOT).equals(normalizedPlace)) {
                    return catalogPlace;
                }
            }
        }
        throw new InvalidReportException("Choose a place from the location list.");
    }
}

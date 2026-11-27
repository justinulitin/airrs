package com.airrs.service;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import org.springframework.stereotype.Service;

import com.airrs.model.Authority;
import com.airrs.model.PlaceCatalog;
import com.airrs.model.Report;

/**
 * Routes catalog locations to staff jurisdictions so authorities only see their assigned areas.
 */
@Service
public class RoutingService {

    private static final Map<String, String> PLACE_JURISDICTIONS = Map.ofEntries(
            Map.entry("Campus Gate", "Campus Security"),
            Map.entry("Campus Library", "Campus Security"),
            Map.entry("Library Entrance", "Campus Security"),
            Map.entry("Student Center", "Campus Security"),
            Map.entry("Main Hall", "Campus Security"),
            Map.entry("Classroom Building", "Campus Security"),
            Map.entry("Parking Area", "Campus Security"),
            Map.entry("Dormitory Area", "Campus Security"),
            Map.entry("East Walkway", "Campus Security"),
            Map.entry("North Walkway", "Campus Security"),
            Map.entry("Covered Court", "Campus Security"),
            Map.entry("Cafeteria", "Campus Security"),
            Map.entry("Transport Stop", "Campus Security"),
            Map.entry("Barangay Streets", "Barangay VAW Desk"));

    private static final Set<String> CAMPUS_ALIASES =
            Set.of("campus", "main campus", "campus security");
    private static final Set<String> BARANGAY_ALIASES =
            Set.of("barangay", "barangay desk", "barangay vaw desk");

    public boolean isInJurisdiction(Authority authority, String place) {
        Objects.requireNonNull(authority, "Authority must not be null.");
        String placeJurisdiction = PLACE_JURISDICTIONS.get(place);
        if (placeJurisdiction == null) {
            return false;
        }
        Set<String> acceptedJurisdictions = placeJurisdiction.equals("Campus Security")
                ? CAMPUS_ALIASES
                : BARANGAY_ALIASES;
        return acceptedJurisdictions.contains(normalize(authority.getJurisdiction()));
    }

    public List<Report> routeReports(Authority authority, List<Report> reports) {
        Objects.requireNonNull(reports, "Reports must not be null.");
        return reports.stream()
                .filter(Objects::nonNull)
                .filter(report -> isInJurisdiction(authority, report.getPlace()))
                .toList();
    }

    public List<String> placesFor(Authority authority) {
        return PlaceCatalog.getPlaces().stream()
                .filter(place -> isInJurisdiction(authority, place))
                .toList();
    }

    private static String normalize(String value) {
        return value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
    }
}

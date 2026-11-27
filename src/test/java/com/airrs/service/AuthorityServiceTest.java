package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCrypt;

import com.airrs.model.Authority;
import com.airrs.model.AuthorityReportView;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.ReportRepository;

/**
 * Verifies jurisdiction isolation, report ordering filters, and reporter-visible authority updates.
 */
class AuthorityServiceTest {

    @TempDir
    Path tempDir;

    private ReportRepository reportRepository;
    private ReportService reportService;
    private AuthorityService authorityService;
    private Authority campusAuthority;

    @BeforeEach
    void setUp() {
        AirrsDataStore dataStore = new AirrsDataStore(tempDir.resolve("authority-data.json"));
        reportRepository = new ReportRepository(dataStore);
        PatternAnalyzer patternAnalyzer = new PatternAnalyzer(reportRepository);
        reportService = new ReportService(
                reportRepository,
                new RuleBasedClassifier(reportRepository, patternAnalyzer),
                patternAnalyzer,
                new PrivacyFilter(),
                new AlertRepository(dataStore),
                new TemplateSummarizer());
        authorityService = new AuthorityService(
                reportRepository,
                reportService,
                patternAnalyzer,
                new RoutingService());
        campusAuthority = new Authority(
                "authority-1",
                "campus-responder",
                BCrypt.hashpw("authority-password", BCrypt.gensalt()),
                "Campus Security",
                "Campus Security");
        campusAuthority.login("authority-password");
    }

    @Test
    void dashboardOnlyIncludesReportsRoutedToTheAuthorityAndAppliesFilters() {
        reportService.submitReport(
                "A person followed me near the campus library after class.",
                "Campus Library",
                IncidentCategory.STALKING,
                null);
        reportService.submitReport(
                "A broken light has left the barangay street dark.",
                "Barangay Streets",
                HazardType.UNLIT_PATH);

        List<AuthorityReportView> reports = authorityService.getReports(campusAuthority, null, null, null);

        assertEquals(1, reports.size());
        assertEquals("Campus Library", reports.get(0).place());
        assertEquals(1, authorityService.getReports(
                campusAuthority, reports.get(0).threatLevel(), Status.RECEIVED, "Campus Library").size());
        assertTrue(authorityService.getPlaces(campusAuthority).contains("Campus Gate"));
        assertFalse(authorityService.getPlaces(campusAuthority).contains("Barangay Streets"));
    }

    @Test
    void authorityUpdatesAreJurisdictionCheckedAndPubliclyVisibleThroughTracking() {
        String trackingCode = reportService.submitReport(
                "A person followed me near the campus library after class.",
                "Campus Library",
                IncidentCategory.STALKING,
                "Authority-only case details");
        String reportId = reportRepository.findByCode(trackingCode).getReportId();

        authorityService.updateStatus(campusAuthority, reportId, Status.UNDER_REVIEW);
        authorityService.overrideThreatLevel(
                campusAuthority, reportId, ThreatLevel.HIGH, "Immediate follow-up is required.");
        authorityService.addPublicNote(
                campusAuthority, reportId, "The review is underway; call 0917 123 4567 if needed.");

        AuthorityReportView detail = authorityService.getReport(campusAuthority, reportId);
        var publicView = reportService.getReportForTracking(trackingCode);

        assertEquals("Authority-only case details", detail.offenderNotes());
        assertEquals(Status.UNDER_REVIEW, publicView.status());
        assertTrue(publicView.threatExplanation().stream()
                .anyMatch(reason -> reason.equals(
                        "Overridden by Campus Security: Immediate follow-up is required.")));
        assertTrue(publicView.publicNotes().get(0).text().contains("[hidden]"));
        assertFalse(publicView.description().contains("Authority-only"));
    }

    @Test
    void authorityCannotOpenOrUpdateReportsOutsideItsJurisdiction() {
        reportService.submitReport(
                "A broken light has left the barangay street dark.",
                "Barangay Streets",
                HazardType.UNLIT_PATH);
        String reportId = reportRepository.findAll().get(0).getReportId();

        assertThrows(UnauthorizedAccessException.class,
                () -> authorityService.getReport(campusAuthority, reportId));
        assertThrows(UnauthorizedAccessException.class,
                () -> authorityService.updateStatus(campusAuthority, reportId, Status.RESOLVED));
    }
}

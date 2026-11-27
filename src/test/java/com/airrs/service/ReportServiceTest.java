package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCrypt;

import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.Status;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.ReportRepository;

/**
 * Exercises valid and invalid submissions and confirms tracking codes are lookup-only secrets.
 */
class ReportServiceTest {

    @TempDir
    Path tempDir;

    private ReportRepository reportRepository;
    private ReportService reportService;

    @BeforeEach
    void setUp() {
        AirrsDataStore dataStore = new AirrsDataStore(tempDir.resolve("report-data.json"));
        reportRepository = new ReportRepository(dataStore);
        PatternAnalyzer patternAnalyzer = new PatternAnalyzer(reportRepository);
        reportService = new ReportService(
                reportRepository,
                new RuleBasedClassifier(reportRepository, patternAnalyzer),
                patternAnalyzer,
                new PrivacyFilter(),
                new AlertRepository(dataStore),
                new TemplateSummarizer());
    }

    @Test
    void acceptsIncidentAndHazardReportsAndRejectsShortDescriptions() {
        String incidentCode = reportService.submitReport(
                "A person followed me near the library entrance.",
                "Library Entrance",
                IncidentCategory.HARASSMENT,
                "Private authority notes");
        String hazardCode = reportService.submitReport(
                "Several lights are broken along the east walkway.",
                "East Walkway",
                HazardType.UNLIT_PATH);

        assertTrue(incidentCode.matches("JD-[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{4}-"
                + "[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{4}"));
        assertTrue(hazardCode.matches("JD-[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{4}-"
                + "[23456789ABCDEFGHJKMNPQRSTUVWXYZ]{4}"));
        assertEquals(2, reportRepository.findAll().size());
        assertThrows(InvalidReportException.class, () -> reportService.submitReport(
                "Too short",
                "Library Entrance",
                IncidentCategory.HARASSMENT,
                ""));
    }

    @Test
    void wrongTrackingCodeDoesNotFindAReport() {
        assertThrows(ReportNotFoundException.class, () -> reportRepository.findByCode("JD-XXXX-XXXX"));
    }

    @Test
    void submissionRejectsDescriptionsOverTheLimitAndPlacesOutsideTheCatalog() {
        String longDescription = "x".repeat(1001);

        assertThrows(InvalidReportException.class, () -> reportService.submitReport(
                longDescription,
                "Campus Gate",
                IncidentCategory.OTHER,
                null));
        assertThrows(InvalidReportException.class, () -> reportService.submitReport(
                "A person followed me near an unlisted area after class.",
                "Unlisted Area",
                IncidentCategory.STALKING,
                null));
    }

    @Test
    void submissionsAreSanitizedClassifiedAndImmediatelyAvailableInTheFeed() {
        reportService.submitReport(
                "A person named Jane Doe followed me near the library.",
                "Campus Library",
                IncidentCategory.STALKING,
                null);
        reportService.submitReport(
                "The lights have been broken along the east walkway for days.",
                "East Walkway",
                HazardType.UNLIT_PATH);

        assertEquals(2, reportService.getFeed(null, null, null).size());
        assertTrue(reportService.getFeed(null, null, null).stream()
                .allMatch(view -> !view.description().contains("Jane Doe")));
        assertTrue(reportService.getFeed(null, null, null).stream()
                .allMatch(view -> !view.threatExplanation().isEmpty()));
    }

    @Test
    void reportTextAndAuthorityNotesDoNotPersistIpAddressesOrNamedPeople() throws Exception {
        reportService.submitReport(
                "A fictional concern mentioned 192.168.1.10 near the library entrance.",
                "Library Entrance",
                IncidentCategory.OTHER,
                "A person named Jane Doe was mentioned at 2001:db8::1.");

        String stored = Files.readString(tempDir.resolve("report-data.json"));
        assertTrue(stored.contains("[hidden]"));
        assertFalse(stored.contains("192.168.1.10"));
        assertFalse(stored.contains("2001:db8::1"));
        assertFalse(stored.contains("Jane Doe"));
    }

    @Test
    void heardAndFlagAreEachLimitedToOnePerAnonymousSession() {
        reportService.submitReport(
                "A person followed me near the campus library after class.",
                "Campus Library",
                IncidentCategory.STALKING,
                null);
        String reportId = reportRepository.findAll().get(0).getReportId();

        reportService.corroborateById(reportId, "session-token");
        assertThrows(InvalidReportException.class,
                () -> reportService.corroborateById(reportId, "session-token"));
        reportService.flagById(reportId, "session-token");
        assertThrows(InvalidReportException.class,
                () -> reportService.flagById(reportId, "session-token"));

        assertEquals(1, reportRepository.findById(reportId).orElseThrow().getCorroborations());
        assertEquals(1, reportRepository.findById(reportId).orElseThrow().getFlagCount());
    }

    @Test
    void publicAuthorityNotesKeepTheirTimestampAfterPersistenceAndTrackingLookup() {
        String trackingCode = reportService.submitReport(
                "A person followed me near the campus library after class.",
                "Campus Library",
                IncidentCategory.STALKING,
                null);
        String reportId = reportRepository.findByCode(trackingCode).getReportId();
        Authority authority = new Authority(
                "authority-1",
                "responder",
                BCrypt.hashpw("authority-password", BCrypt.gensalt()),
                "Campus Security",
                "Campus");
        authority.login("authority-password");
        reportService.addPublicNote(authority, reportId, "The review has started.");

        var note = reportService.getReportForTracking(trackingCode).publicNotes().get(0);
        var reloadedReport = new ReportRepository(new AirrsDataStore(tempDir.resolve("report-data.json")))
                .findByCode(trackingCode)
                .getPublicView();

        assertEquals("The review has started.", note.text());
        assertEquals(note, reloadedReport.publicNotes().get(0));
    }

    @Test
    void adminCannotPerformAuthorityOnlyReportUpdates() {
        String passwordHash = BCrypt.hashpw("admin-password", BCrypt.gensalt());
        Admin admin = new Admin("admin-1", "admin", passwordHash);
        admin.login("admin-password");

        assertThrows(UnauthorizedAccessException.class,
                () -> reportService.updateStatus(admin, "missing-report", Status.RESOLVED));
    }
}

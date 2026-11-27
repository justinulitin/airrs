package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.bcrypt.BCrypt;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.HazardReport;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentReport;
import com.airrs.model.Report;
import com.airrs.model.ThreatLevel;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.ReportRepository;
import com.airrs.repository.UserRepository;

/**
 * Verifies demo data is complete, fictional, and only inserted into an empty data store.
 */
class DemoDataLoaderTest {

    @TempDir
    Path tempDir;

    private AirrsDataStore dataStore;
    private ReportRepository reportRepository;
    private UserRepository userRepository;
    private AlertRepository alertRepository;
    private DemoDataLoader demoDataLoader;

    @BeforeEach
    void setUp() {
        dataStore = new AirrsDataStore(tempDir.resolve("demo-data.json"));
        reportRepository = new ReportRepository(dataStore);
        userRepository = new UserRepository(dataStore);
        alertRepository = new AlertRepository(dataStore);
        PatternAnalyzer patternAnalyzer = new PatternAnalyzer(reportRepository);
        RuleBasedClassifier classifier = new RuleBasedClassifier(reportRepository, patternAnalyzer);
        demoDataLoader = new DemoDataLoader(
                dataStore,
                reportRepository,
                userRepository,
                alertRepository,
                classifier,
                patternAnalyzer,
                new TemplateSummarizer());
    }

    @Test
    void seedsFifteenFictionalReportsAllCategoriesLevelsAccountsAndOneCluster() throws Exception {
        demoDataLoader.run(new DefaultApplicationArguments(new String[0]));

        var reports = reportRepository.findAll();
        assertEquals(15, reports.size());
        assertTrue(reports.stream().map(Report::getPlace).distinct().count() >= 4);
        assertEquals(EnumSet.allOf(IncidentCategory.class), reports.stream()
                .filter(IncidentReport.class::isInstance)
                .map(IncidentReport.class::cast)
                .map(IncidentReport::getCategory)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(IncidentCategory.class))));
        assertEquals(EnumSet.allOf(HazardType.class), reports.stream()
                .filter(HazardReport.class::isInstance)
                .map(HazardReport.class::cast)
                .map(HazardReport::getHazardType)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(HazardType.class))));
        assertEquals(EnumSet.allOf(ThreatLevel.class), reports.stream()
                .map(Report::getThreatLevel)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(ThreatLevel.class))));

        LocalDateTime now = LocalDateTime.now();
        assertTrue(reports.stream().allMatch(report ->
                !report.getCreatedAt().isAfter(now)
                        && !report.getCreatedAt().isBefore(now.minusDays(45))));
        assertEquals(1, alertRepository.findAll().size());
        assertEquals(3, alertRepository.findAll().get(0).getCount());
        assertEquals(3, userRepository.findAll().size());
        assertEquals(2, userRepository.findAll().stream().filter(Authority.class::isInstance).count());
        assertEquals(1, userRepository.findAll().stream().filter(Admin.class::isInstance).count());
        AuthService authService = new AuthService(userRepository);
        assertTrue(authService.login("demo-campus", "CampusDemo2026!").isPresent());
        assertTrue(authService.login("demo-barangay", "BarangayDemo2026!").isPresent());
        assertTrue(authService.login("demo-admin", "AdminDemo2026!").isPresent());

        String stored = Files.readString(tempDir.resolve("demo-data.json"));
        assertFalse(stored.contains("CampusDemo2026!"));
        assertFalse(stored.contains("BarangayDemo2026!"));
        assertFalse(stored.contains("AdminDemo2026!"));
        assertFalse(Pattern.compile("JD-[A-Z0-9]{4}-[A-Z0-9]{4}").matcher(stored).find());
        assertFalse(Pattern.compile("\\b\\d{1,3}(?:\\.\\d{1,3}){3}\\b").matcher(stored).find());

        demoDataLoader.run(new DefaultApplicationArguments(new String[0]));
        assertEquals(15, reportRepository.findAll().size());
        assertEquals(3, userRepository.findAll().size());
        assertEquals(1, alertRepository.findAll().size());
    }

    @Test
    void doesNotSeedWhenAnyPersistedDataAlreadyExists() {
        String passwordHash = BCrypt.hashpw("existing-password", BCrypt.gensalt());
        userRepository.save(
                new Admin("existing-admin", "existing-admin", passwordHash),
                passwordHash);

        demoDataLoader.run(new DefaultApplicationArguments(new String[0]));

        assertTrue(reportRepository.findAll().isEmpty());
        assertEquals(1, userRepository.findAll().size());
        assertTrue(alertRepository.findAll().isEmpty());
    }

    @Test
    void logsAndContinuesWhenDemoDataCannotBePersisted() {
        AirrsDataStore directoryStore = new AirrsDataStore(tempDir);
        ReportRepository reports = new ReportRepository(directoryStore);
        UserRepository users = new UserRepository(directoryStore);
        AlertRepository alerts = new AlertRepository(directoryStore);
        PatternAnalyzer analyzer = new PatternAnalyzer(reports);
        DemoDataLoader loader = new DemoDataLoader(
                directoryStore,
                reports,
                users,
                alerts,
                new RuleBasedClassifier(reports, analyzer),
                analyzer,
                new TemplateSummarizer());

        assertDoesNotThrow(() -> loader.run(new DefaultApplicationArguments(new String[0])));
        assertTrue(directoryStore.isEmpty());
    }
}

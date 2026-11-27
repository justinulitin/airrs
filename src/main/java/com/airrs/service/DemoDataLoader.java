package com.airrs.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.stereotype.Component;

import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.HazardReport;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentCluster;
import com.airrs.model.IncidentReport;
import com.airrs.model.Report;
import com.airrs.model.ReportType;
import com.airrs.model.ThreatClassifier;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.ReportRepository;
import com.airrs.repository.UserRepository;
import com.airrs.util.HashUtil;

/**
 * Adds fictional presentation reports and staff accounts only to a completely empty data store.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnProperty(name = "airrs.demo-data.enabled", havingValue = "true", matchIfMissing = true)
public class DemoDataLoader implements ApplicationRunner {

    private static final System.Logger LOGGER = System.getLogger(DemoDataLoader.class.getName());
    private static final String CAMPUS_USERNAME = "demo-campus";
    private static final String CAMPUS_PASSWORD = "CampusDemo2026!";
    private static final String BARANGAY_USERNAME = "demo-barangay";
    private static final String BARANGAY_PASSWORD = "BarangayDemo2026!";
    private static final String ADMIN_USERNAME = "demo-admin";
    private static final String ADMIN_PASSWORD = "AdminDemo2026!";

    private final AirrsDataStore dataStore;
    private final ReportRepository reportRepository;
    private final UserRepository userRepository;
    private final AlertRepository alertRepository;
    private final ThreatClassifier threatClassifier;
    private final PatternAnalyzer patternAnalyzer;
    private final TemplateSummarizer summarizer;

    public DemoDataLoader(
            AirrsDataStore dataStore,
            ReportRepository reportRepository,
            UserRepository userRepository,
            AlertRepository alertRepository,
            ThreatClassifier threatClassifier,
            PatternAnalyzer patternAnalyzer,
            TemplateSummarizer summarizer) {
        this.dataStore = dataStore;
        this.reportRepository = reportRepository;
        this.userRepository = userRepository;
        this.alertRepository = alertRepository;
        this.threatClassifier = threatClassifier;
        this.patternAnalyzer = patternAnalyzer;
        this.summarizer = summarizer;
    }

    @Override
    public void run(ApplicationArguments arguments) {
        if (!dataStore.isEmpty()) {
            return;
        }
        try {
            seedReports();
            seedStaffAccounts();
            for (IncidentCluster cluster : patternAnalyzer.detectClusters(reportRepository.findAll())) {
                alertRepository.saveOrUpdate(cluster, summarizer.summarize(cluster));
            }
            printDemoCredentials();
        } catch (AirrsDataStore.DataStoreException exception) {
            LOGGER.log(System.Logger.Level.ERROR,
                    "Demo data seeding stopped because AIRRS data could not be persisted. {0}",
                    exception.getMessage());
        }
    }

    private void seedReports() {
        LocalDateTime now = LocalDateTime.now();
        for (DemoReport demo : demoReports()) {
            Report report = demo.toReport(now.minusDays(demo.daysAgo()));
            report.applyClassification(
                    threatClassifier.classify(report), threatClassifier.explain(report));
            reportRepository.save(report);
        }
        for (Report report : reportRepository.findAll()) {
            report.applyClassification(
                    threatClassifier.classify(report), threatClassifier.explain(report));
            reportRepository.save(report);
        }
    }

    private void seedStaffAccounts() {
        String campusHash = BCrypt.hashpw(CAMPUS_PASSWORD, BCrypt.gensalt());
        userRepository.save(
                new Authority(
                        UUID.randomUUID().toString(),
                        CAMPUS_USERNAME,
                        campusHash,
                        "Campus Security",
                        "Campus Security"),
                campusHash);

        String barangayHash = BCrypt.hashpw(BARANGAY_PASSWORD, BCrypt.gensalt());
        userRepository.save(
                new Authority(
                        UUID.randomUUID().toString(),
                        BARANGAY_USERNAME,
                        barangayHash,
                        "Barangay VAW Desk",
                        "Barangay VAW Desk"),
                barangayHash);

        String adminHash = BCrypt.hashpw(ADMIN_PASSWORD, BCrypt.gensalt());
        userRepository.save(
                new Admin(UUID.randomUUID().toString(), ADMIN_USERNAME, adminHash),
                adminHash);
    }

    private static List<DemoReport> demoReports() {
        return List.of(
                DemoReport.incident(IncidentCategory.HARASSMENT, "Campus Library", 44,
                        "DEMO scenario: unwanted remarks were reported near the campus library entrance."),
                DemoReport.incident(IncidentCategory.STALKING, "Campus Gate", 25,
                        "DEMO scenario: repeated unwanted presence was reported near the campus gate."),
                DemoReport.incident(IncidentCategory.ASSAULT, "Dormitory Area", 38,
                        "DEMO scenario: a fictional assault report is included to demonstrate high-priority review."),
                DemoReport.incident(IncidentCategory.THREAT, "Barangay Streets", 31,
                        "DEMO scenario: a fictional threat report is included for authority review practice."),
                DemoReport.incident(IncidentCategory.OTHER, "Covered Court", 43,
                        "DEMO near-miss: an unrelated concern was reported at the covered court."),
                DemoReport.hazard(HazardType.UNLIT_PATH, "East Walkway", 41,
                        "DEMO scenario: a path lighting concern was reported along the east walkway."),
                DemoReport.hazard(HazardType.UNMONITORED_AREA, "Parking Area", 34,
                        "DEMO scenario: a request for better monitoring was reported in the parking area."),
                DemoReport.hazard(HazardType.BROKEN_FACILITY, "Main Hall", 28,
                        "DEMO scenario: a broken facility was reported inside the main hall."),
                DemoReport.hazard(HazardType.OTHER, "Student Center", 19,
                        "DEMO scenario: a general facility concern was reported at the student center."),
                DemoReport.incident(IncidentCategory.STALKING, "Campus Gate", 14,
                        "DEMO scenario: another repeated unwanted presence was reported near the campus gate."),
                DemoReport.incident(IncidentCategory.OTHER, "Covered Court", 16,
                        "DEMO near-miss: a second unrelated concern was reported at the covered court."),
                DemoReport.incident(IncidentCategory.STALKING, "Campus Gate", 5,
                        "DEMO scenario: a third repeated unwanted presence was reported near the campus gate."),
                DemoReport.incident(IncidentCategory.STALKING, "Library Entrance", 11,
                        "DEMO scenario: a separate repeated unwanted presence was reported by the library entrance."),
                DemoReport.incident(IncidentCategory.THREAT, "Campus Gate", 2,
                        "DEMO scenario: a fictional threat report demonstrates the urgent review state."),
                DemoReport.hazard(HazardType.UNLIT_PATH, "North Walkway", 8,
                        "DEMO scenario: a path lighting concern was reported along the north walkway."));
    }

    private static void printDemoCredentials() {
        LOGGER.log(System.Logger.Level.INFO, """
                AIRRS presentation accounts (DEMO ONLY; do not use outside local demonstrations):
                Campus Security: username={0}, password={1}
                Barangay VAW Desk: username={2}, password={3}
                Admin: username={4}, password={5}
                """,
                CAMPUS_USERNAME,
                CAMPUS_PASSWORD,
                BARANGAY_USERNAME,
                BARANGAY_PASSWORD,
                ADMIN_USERNAME,
                ADMIN_PASSWORD);
    }

    private record DemoReport(
            ReportType type,
            IncidentCategory incidentCategory,
            HazardType hazardType,
            String place,
            int daysAgo,
            String description) {

        private static DemoReport incident(
                IncidentCategory category, String place, int daysAgo, String description) {
            return new DemoReport(ReportType.INCIDENT, category, null, place, daysAgo, description);
        }

        private static DemoReport hazard(
                HazardType hazardType, String place, int daysAgo, String description) {
            return new DemoReport(ReportType.HAZARD, null, hazardType, place, daysAgo, description);
        }

        private Report toReport(LocalDateTime createdAt) {
            String reportId = UUID.randomUUID().toString();
            String codeHash = HashUtil.sha256(HashUtil.generateTrackingCode());
            if (type == ReportType.INCIDENT) {
                return new IncidentReport(
                        reportId,
                        codeHash,
                        description,
                        place,
                        createdAt,
                        incidentCategory,
                        "");
            }
            return new HazardReport(
                    reportId,
                    codeHash,
                    description,
                    place,
                    createdAt,
                    hazardType);
        }
    }
}

package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.ReportRepository;

/**
 * Confirms recurrence alerts are raised at the configured cluster threshold and persist without duplicates.
 */
class RecurrenceAlertTest {

    @TempDir
    Path tempDir;

    @Test
    void createsOneAlertOnTheThirdMatchingReportAndUpdatesItsCount() {
        Path dataFile = tempDir.resolve("alerts-data.json");
        AirrsDataStore dataStore = new AirrsDataStore(dataFile);
        ReportRepository reports = new ReportRepository(dataStore);
        AlertRepository alerts = new AlertRepository(dataStore);
        PatternAnalyzer analyzer = new PatternAnalyzer(reports);
        ReportService service = new ReportService(
                reports,
                new RuleBasedClassifier(reports, analyzer),
                analyzer,
                new PrivacyFilter(),
                alerts,
                new TemplateSummarizer());

        service.submitReport(
                "A person repeatedly followed someone near the campus gate.",
                "Campus Gate",
                IncidentCategory.STALKING,
                null);
        assertEquals(0, alerts.findAll().size());

        service.submitReport(
                "A person repeatedly followed someone near the campus gate again.",
                "Campus Gate",
                IncidentCategory.STALKING,
                null);
        assertEquals(0, alerts.findAll().size());

        service.submitReport(
                "A third person was followed near the campus gate after classes.",
                "Campus Gate",
                IncidentCategory.STALKING,
                null);
        assertEquals(1, alerts.findAll().size());
        assertEquals(3, alerts.findAll().get(0).getCount());
        org.junit.jupiter.api.Assertions.assertTrue(
                alerts.findAll().get(0).getSummary().contains("3 STALKING reports at Campus Gate"));

        service.submitReport(
                "Another person was followed near the campus gate after class.",
                "Campus Gate",
                IncidentCategory.STALKING,
                null);
        assertEquals(1, alerts.findAll().size());
        assertEquals(4, alerts.findAll().get(0).getCount());

        assertEquals(1, new AlertRepository(new AirrsDataStore(dataFile)).findAll().size());
    }

    @Test
    void hazardsDoNotCreateIncidentRecurrenceAlerts() {
        AirrsDataStore dataStore = new AirrsDataStore(tempDir.resolve("hazards-data.json"));
        ReportRepository reports = new ReportRepository(dataStore);
        AlertRepository alerts = new AlertRepository(dataStore);
        PatternAnalyzer analyzer = new PatternAnalyzer(reports);
        ReportService service = new ReportService(
                reports,
                new RuleBasedClassifier(reports, analyzer),
                analyzer,
                new PrivacyFilter(),
                alerts,
                new TemplateSummarizer());

        for (int report = 0; report < 3; report++) {
            service.submitReport(
                    "The lighting has been broken on this path for several days.",
                    "Campus Gate",
                    HazardType.UNLIT_PATH);
        }

        assertEquals(0, alerts.findAll().size());
    }
}

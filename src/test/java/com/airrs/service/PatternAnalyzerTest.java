package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.airrs.model.HazardReport;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentCluster;
import com.airrs.model.IncidentReport;
import com.airrs.model.Report;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.ReportRepository;
import com.airrs.util.HashUtil;

/**
 * Verifies 30-day recurrence detection and labeled place-category hotspot counts.
 */
class PatternAnalyzerTest {

    @TempDir
    Path tempDir;

    private ReportRepository reportRepository;
    private PatternAnalyzer analyzer;

    @BeforeEach
    void setUp() {
        reportRepository = new ReportRepository(new AirrsDataStore(tempDir.resolve("pattern-data.json")));
        analyzer = new PatternAnalyzer(reportRepository);
    }

    @Test
    void createsAClusterForThreeReportsWithinThirtyDays() {
        LocalDateTime now = LocalDateTime.now();
        List<Report> reports = List.of(
                incident("1", now.minusDays(20)),
                incident("2", now.minusDays(10)),
                incident("3", now));

        List<IncidentCluster> clusters = analyzer.detectClusters(reports);

        assertEquals(1, clusters.size());
        assertEquals(3, clusters.getFirst().getReports().size());
        assertEquals("North Walkway", clusters.getFirst().getPlace());
    }

    @Test
    void doesNotCreateAClusterForOnlyTwoReports() {
        LocalDateTime now = LocalDateTime.now();
        assertEquals(0, analyzer.detectClusters(List.of(
                incident("1", now.minusDays(1)),
                incident("2", now))).size());
    }

    @Test
    void buildsCountsAlongsideSortedPlaceAndCategoryLabels() {
        LocalDateTime now = LocalDateTime.now();
        List<Report> reports = List.of(
                incident("1", now),
                incident("2", now),
                new HazardReport(
                        "3",
                        HashUtil.sha256("code-3"),
                        "The walkway lights are broken at night.",
                        "North Walkway",
                        now,
                        HazardType.UNLIT_PATH));

        HotspotMatrix matrix = analyzer.buildHotspotMatrix(reports);

        assertEquals(1, matrix.places().length);
        assertEquals(2, matrix.categories().length);
        assertEquals(3, matrix.counts()[0][0] + matrix.counts()[0][1]);
    }

    @Test
    void buildsMatrixFromRepositoryContentsWhenNoListIsProvided() {
        reportRepository.save(incident("persisted", LocalDateTime.now()));

        HotspotMatrix matrix = analyzer.buildHotspotMatrix();

        assertEquals(1, matrix.counts()[0][0]);
    }

    private static IncidentReport incident(String id, LocalDateTime createdAt) {
        return new IncidentReport(
                id,
                HashUtil.sha256("code-" + id),
                "A person followed me near this walkway.",
                "North Walkway",
                createdAt,
                IncidentCategory.HARASSMENT,
                "");
    }
}

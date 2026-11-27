package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentReport;
import com.airrs.model.ThreatLevel;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.ReportRepository;
import com.airrs.util.HashUtil;

/**
 * Checks the classifier assigns levels from readable weights and explains its decision.
 */
class RuleBasedClassifierTest {

    @TempDir
    Path tempDir;

    @Test
    void highRiskKeywordsRaiseTheLevelAndAppearInTheExplanation() {
        ReportRepository repository = new ReportRepository(
                new AirrsDataStore(tempDir.resolve("classifier-data.json")));
        PatternAnalyzer analyzer = new PatternAnalyzer(repository);
        RuleBasedClassifier classifier = new RuleBasedClassifier(repository, analyzer);
        IncidentReport report = new IncidentReport(
                "high-risk",
                HashUtil.sha256("high-risk-code"),
                "A person followed me and threatened me with a knife.",
                "North Walkway",
                LocalDateTime.now(),
                IncidentCategory.HARASSMENT,
                "");

        assertEquals(ThreatLevel.HIGH, classifier.classify(report));
        assertTrue(classifier.explain(report).contains("- Keyword 'knife': +2."));
    }

    @Test
    void lowRiskKeywordsDoNotRaiseTheBaseLevel() {
        ReportRepository repository = new ReportRepository(
                new AirrsDataStore(tempDir.resolve("low-risk-data.json")));
        PatternAnalyzer analyzer = new PatternAnalyzer(repository);
        RuleBasedClassifier classifier = new RuleBasedClassifier(repository, analyzer);
        IncidentReport report = new IncidentReport(
                "low-risk",
                HashUtil.sha256("low-risk-code"),
                "Someone was staring and making cat-call noises.",
                "Main Hall",
                LocalDateTime.now(),
                IncidentCategory.HARASSMENT,
                "");

        assertEquals(ThreatLevel.LOW, classifier.classify(report));
    }
}

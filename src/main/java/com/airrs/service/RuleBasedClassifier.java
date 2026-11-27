package com.airrs.service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.airrs.model.IncidentCluster;
import com.airrs.model.Report;
import com.airrs.model.ThreatClassifier;
import com.airrs.model.ThreatLevel;
import com.airrs.repository.ReportRepository;

/**
 * Assigns explainable threat levels from report content and known recurrence context.
 */
@Service
public class RuleBasedClassifier implements ThreatClassifier {

    private static final int RECURRENCE_BONUS = 1;
    private static final int MAX_CORROBORATION_BONUS = 2;
    private static final int HIGH_THRESHOLD = 3;
    private static final int MEDIUM_THRESHOLD = 2;
    private static final Map<String, Integer> KEYWORD_WEIGHTS = keywordWeights();

    private final ReportRepository reportRepository;
    private final PatternAnalyzer patternAnalyzer;

    public RuleBasedClassifier(ReportRepository reportRepository, PatternAnalyzer patternAnalyzer) {
        this.reportRepository = Objects.requireNonNull(reportRepository, "Report repository must not be null.");
        this.patternAnalyzer = Objects.requireNonNull(patternAnalyzer, "Pattern analyzer must not be null.");
    }

    @Override
    public ThreatLevel classify(Report report) {
        return assess(report).level();
    }

    @Override
    public List<String> explain(Report report) {
        return assess(report).reasons();
    }

    private Assessment assess(Report report) {
        Objects.requireNonNull(report, "Report must not be null.");
        int score = report.getBaseScore();
        List<String> reasons = new ArrayList<>();
        reasons.add("- Base score for " + report.getPublicView().category() + ": +" + report.getBaseScore() + ".");

        String description = report.getDescription().toLowerCase(Locale.ROOT);
        for (Map.Entry<String, Integer> keyword : KEYWORD_WEIGHTS.entrySet()) {
            if (description.contains(keyword.getKey())) {
                score += keyword.getValue();
                reasons.add("- Keyword '" + keyword.getKey() + "': +" + keyword.getValue() + ".");
            }
        }

        String place = report.getPlace().toLowerCase(Locale.ROOT);
        if (containsAny(place, "dark", "isolated", "unlit", "secluded", "unmonitored")) {
            score++;
            reasons.add("- Location is dark, isolated, or unmonitored: +1.");
        }

        if (isInRecurrenceCluster(report)) {
            score += RECURRENCE_BONUS;
            reasons.add("- A 30-day recurrence cluster exists: +" + RECURRENCE_BONUS + ".");
        }

        int corroborationBonus = Math.min(report.getCorroborations(), MAX_CORROBORATION_BONUS);
        if (corroborationBonus > 0) {
            score += corroborationBonus;
            reasons.add("- Corroborations: +" + corroborationBonus + ".");
        }

        ThreatLevel level = levelFor(score);
        reasons.add("- Total score: " + score + "; assigned level: " + level.getLabel() + ".");
        return new Assessment(score, level, List.copyOf(reasons));
    }

    private boolean isInRecurrenceCluster(Report report) {
        List<Report> candidates = new ArrayList<>(reportRepository.findAll());
        if (candidates.stream().noneMatch(candidate ->
                candidate.getReportId().equals(report.getReportId()))) {
            candidates.add(report);
        }
        return patternAnalyzer.detectClusters(candidates).stream()
                .map(IncidentCluster::getReports)
                .anyMatch(clusterReports -> clusterReports.stream()
                        .anyMatch(candidate -> candidate.getReportId().equals(report.getReportId())));
    }

    private static ThreatLevel levelFor(int score) {
        if (score >= HIGH_THRESHOLD) {
            return ThreatLevel.HIGH;
        }
        if (score >= MEDIUM_THRESHOLD) {
            return ThreatLevel.MEDIUM;
        }
        return ThreatLevel.LOW;
    }

    private static boolean containsAny(String text, String... words) {
        for (String word : words) {
            if (text.contains(word)) {
                return true;
            }
        }
        return false;
    }

    private static Map<String, Integer> keywordWeights() {
        Map<String, Integer> weights = new LinkedHashMap<>();
        weights.put("touched", 2);
        weights.put("followed", 2);
        weights.put("threat", 2);
        weights.put("weapon", 2);
        weights.put("grabbed", 2);
        weights.put("knife", 2);
        weights.put("cat-call", 0);
        weights.put("staring", 0);
        return Collections.unmodifiableMap(weights);
    }

    /**
     * Keeps the score, selected level, and explanation together for one deterministic assessment.
     */
    private record Assessment(int score, ThreatLevel level, List<String> reasons) {
    }
}

package com.airrs.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.airrs.model.Authority;
import com.airrs.model.HazardReport;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentCluster;
import com.airrs.model.IncidentReport;
import com.airrs.model.PlaceCatalog;
import com.airrs.model.PublicReportView;
import com.airrs.model.RecurrenceAlert;
import com.airrs.model.Report;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.User;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.ReportRepository;
import com.airrs.util.HashUtil;

/**
 * Coordinates report validation, privacy filtering, classification, persistence, and staff actions.
 */
@Service
public class ReportService {

    private final ReportRepository reportRepository;
    private final RuleBasedClassifier classifier;
    private final PatternAnalyzer patternAnalyzer;
    private final PrivacyFilter privacyFilter;
    private final AlertRepository alertRepository;
    private final TemplateSummarizer summarizer;

    public ReportService(
            ReportRepository reportRepository,
            RuleBasedClassifier classifier,
            PatternAnalyzer patternAnalyzer,
            PrivacyFilter privacyFilter,
            AlertRepository alertRepository,
            TemplateSummarizer summarizer) {
        this.reportRepository = Objects.requireNonNull(reportRepository, "Report repository must not be null.");
        this.classifier = Objects.requireNonNull(classifier, "Threat classifier must not be null.");
        this.patternAnalyzer = Objects.requireNonNull(patternAnalyzer, "Pattern analyzer must not be null.");
        this.privacyFilter = Objects.requireNonNull(privacyFilter, "Privacy filter must not be null.");
        this.alertRepository = Objects.requireNonNull(alertRepository, "Alert repository must not be null.");
        this.summarizer = Objects.requireNonNull(summarizer, "Template summarizer must not be null.");
    }

    public String submitReport(
            String description,
            String place,
            IncidentCategory category,
            String offenderNotes) {
        place = validateSubmission(description, place);
        if (category == null) {
            throw new InvalidReportException("Incident category must not be null.");
        }
        String safeDescription = privacyFilter.sanitize(description);
        String safeOffenderNotes = offenderNotes == null ? "" : privacyFilter.sanitize(offenderNotes);
        String trackingCode = HashUtil.generateTrackingCode();
        IncidentReport report = new IncidentReport(
                UUID.randomUUID().toString(),
                HashUtil.sha256(trackingCode),
                safeDescription,
                place,
                LocalDateTime.now(),
                category,
                safeOffenderNotes);
        applyClassification(report);
        reportRepository.save(report, safeOffenderNotes);
        updateRecurrenceAlerts();
        return trackingCode;
    }

    public String submitReport(String description, String place, HazardType hazardType) {
        place = validateSubmission(description, place);
        if (hazardType == null) {
            throw new InvalidReportException("Hazard type must not be null.");
        }
        String safeDescription = privacyFilter.sanitize(description);
        String trackingCode = HashUtil.generateTrackingCode();
        HazardReport report = new HazardReport(
                UUID.randomUUID().toString(),
                HashUtil.sha256(trackingCode),
                safeDescription,
                place,
                LocalDateTime.now(),
                hazardType);
        applyClassification(report);
        reportRepository.save(report);
        updateRecurrenceAlerts();
        return trackingCode;
    }

    public PublicReportView getReportForTracking(String rawTrackingCode) {
        return reportRepository.findByCode(rawTrackingCode).getPublicView();
    }

    public List<RecurrenceAlert> getRecurrenceAlerts() {
        return alertRepository.findAll();
    }

    public void corroborate(String rawTrackingCode, String sessionToken) {
        Report report = reportRepository.findByCode(rawTrackingCode);
        report.addCorroboration(sessionToken);
        applyClassification(report);
        reportRepository.save(report);
    }

    public void corroborateById(String reportId, String sessionToken) {
        Report report = findById(reportId);
        report.addCorroboration(sessionToken);
        applyClassification(report);
        reportRepository.save(report);
    }

    public void flag(String rawTrackingCode, String sessionToken) {
        Report report = reportRepository.findByCode(rawTrackingCode);
        report.flag(sessionToken);
        reportRepository.save(report);
    }

    public void flagById(String reportId, String sessionToken) {
        Report report = findById(reportId);
        report.flag(sessionToken);
        reportRepository.save(report);
    }

    public List<PublicReportView> getFeed(String category, String place, ThreatLevel level) {
        return reportRepository.filter(category, place, level).stream()
                .filter(report -> !report.isRemoved())
                .map(Report::getPublicView)
                .sorted(Comparator.comparing(PublicReportView::createdAt).reversed())
                .toList();
    }

    public List<PublicReportView> getDashboard() {
        List<Report> reports = new ArrayList<>(reportRepository.findAll());
        reports.removeIf(Report::isRemoved);
        Map<String, Integer> recurrenceCounts = recurrenceCounts(reports);
        reports.sort(Comparator
                .comparingInt((Report report) -> report.getThreatLevel().getValue()).reversed()
                .thenComparing(
                        (Report report) -> recurrenceCounts.getOrDefault(report.getReportId(), 0),
                        Comparator.reverseOrder())
                .thenComparing(Report::getCreatedAt, Comparator.reverseOrder()));
        return reports.stream().map(Report::getPublicView).toList();
    }

    public void updateStatus(User actor, String reportId, Status status) {
        Authority authority = requireAuthority(actor, "update_status");
        Report report = findById(reportId);
        authority.updateStatus(report, status);
        reportRepository.save(report);
    }

    public void overrideLevel(User actor, String reportId, ThreatLevel level, String reason) {
        Authority authority = requireAuthority(actor, "override_threat_level");
        Report report = findById(reportId);
        String sanitizedReason = privacyFilter.sanitize(reason);
        String sanitizedAgency = privacyFilter.sanitize(authority.getAgency());
        authority.overrideThreatLevel(
                report, level, "Overridden by " + sanitizedAgency + ": " + sanitizedReason);
        reportRepository.save(report);
    }

    public void addPublicNote(User actor, String reportId, String note) {
        Authority authority = requireAuthority(actor, "add_public_note");
        Report report = findById(reportId);
        authority.addPublicNote(report, privacyFilter.sanitize(note));
        reportRepository.save(report);
    }

    private void applyClassification(Report report) {
        ThreatLevel level = classifier.classify(report);
        report.applyClassification(level, classifier.explain(report));
    }

    private void updateRecurrenceAlerts() {
        for (IncidentCluster cluster : patternAnalyzer.detectClusters(reportRepository.findAll())) {
            alertRepository.saveOrUpdate(cluster, summarizer.summarize(cluster));
        }
    }

    private static String validateSubmission(String description, String place) {
        if (description == null || description.trim().length() < 20) {
            throw new InvalidReportException("Report description must contain at least 20 characters.");
        }
        if (description.trim().length() > 1000) {
            throw new InvalidReportException("Report description must not exceed 1000 characters.");
        }
        return PlaceCatalog.validate(place);
    }

    private Report findById(String reportId) {
        if (reportId == null || reportId.isBlank()) {
            throw new ReportNotFoundException("report");
        }
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new ReportNotFoundException(reportId));
    }

    private static Authority requireAuthority(User actor, String action) {
        if (!(actor instanceof Authority authority) || !authority.hasPermission(action)) {
            throw new UnauthorizedAccessException("An authenticated authority is required to " + action + ".");
        }
        return authority;
    }

    private Map<String, Integer> recurrenceCounts(List<Report> reports) {
        Map<String, Integer> counts = new HashMap<>();
        for (IncidentCluster cluster : patternAnalyzer.detectClusters(reports)) {
            for (Report report : cluster.getReports()) {
                counts.merge(report.getReportId(), cluster.getReports().size(), Math::max);
            }
        }
        return counts;
    }
}

package com.airrs.service;

import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Service;

import com.airrs.model.Authority;
import com.airrs.model.AuthorityReportView;
import com.airrs.model.HazardReport;
import com.airrs.model.IncidentCluster;
import com.airrs.model.IncidentReport;
import com.airrs.model.RecurrenceAlert;
import com.airrs.model.Report;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.User;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.ReportRepository;

/**
 * Limits authority dashboards and report actions to the responder's assigned jurisdiction.
 */
@Service
public class AuthorityService {

    private final ReportRepository reportRepository;
    private final ReportService reportService;
    private final PatternAnalyzer patternAnalyzer;
    private final RoutingService routingService;

    public AuthorityService(
            ReportRepository reportRepository,
            ReportService reportService,
            PatternAnalyzer patternAnalyzer,
            RoutingService routingService) {
        this.reportRepository = Objects.requireNonNull(reportRepository, "Report repository must not be null.");
        this.reportService = Objects.requireNonNull(reportService, "Report service must not be null.");
        this.patternAnalyzer = Objects.requireNonNull(patternAnalyzer, "Pattern analyzer must not be null.");
        this.routingService = Objects.requireNonNull(routingService, "Routing service must not be null.");
    }

    public List<AuthorityReportView> getReports(
            Authority actor,
            ThreatLevel urgency,
            Status status,
            String place) {
        requireAuthority(actor);
        List<Report> routedReports = activeReports(actor);
        Map<String, Integer> recurrenceCounts = recurrenceCounts(routedReports);
        return routedReports.stream()
                .filter(report -> urgency == null || report.getThreatLevel() == urgency)
                .filter(report -> status == null || report.getStatus() == status)
                .filter(report -> place == null || place.isBlank()
                        || report.getPlace().equalsIgnoreCase(place.trim()))
                .map(report -> toAuthorityView(
                        report, actor, recurrenceCounts.getOrDefault(report.getReportId(), 0)))
                .sorted(Comparator
                        .comparingInt((AuthorityReportView report) -> report.threatLevel().getValue()).reversed()
                        .thenComparing(AuthorityReportView::recurrenceCount, Comparator.reverseOrder())
                        .thenComparing(AuthorityReportView::createdAt, Comparator.reverseOrder()))
                .toList();
    }

    public List<RecurrenceAlert> getAlerts(Authority actor) {
        requireAuthority(actor);
        return reportService.getRecurrenceAlerts().stream()
                .filter(alert -> routingService.isInJurisdiction(actor, alert.getPlace()))
                .toList();
    }

    public HotspotMatrix getHotspotMatrix(Authority actor) {
        requireAuthority(actor);
        return patternAnalyzer.buildHotspotMatrix(activeReports(actor));
    }

    public List<String> getPlaces(Authority actor) {
        requireAuthority(actor);
        return routingService.placesFor(actor);
    }

    public AuthorityReportView getReport(Authority actor, String reportId) {
        Report report = requireAccessibleReport(actor, reportId);
        return toAuthorityView(report, actor, recurrenceCounts(activeReports(actor))
                .getOrDefault(report.getReportId(), 0));
    }

    public void updateStatus(Authority actor, String reportId, Status status) {
        requireAccessibleReport(actor, reportId);
        reportService.updateStatus(actor, reportId, status);
    }

    public void overrideThreatLevel(Authority actor, String reportId, ThreatLevel level, String reason) {
        requireAccessibleReport(actor, reportId);
        reportService.overrideLevel(actor, reportId, level, reason);
    }

    public void addPublicNote(Authority actor, String reportId, String note) {
        requireAccessibleReport(actor, reportId);
        reportService.addPublicNote(actor, reportId, note);
    }

    private List<Report> activeReports(Authority actor) {
        return routingService.routeReports(actor, reportRepository.findAll()).stream()
                .filter(report -> !report.isRemoved())
                .toList();
    }

    private Report requireAccessibleReport(Authority actor, String reportId) {
        requireAuthority(actor);
        if (reportId == null || reportId.isBlank()) {
            throw new ReportNotFoundException("report");
        }
        Report report = reportRepository.findById(reportId)
                .orElseThrow(() -> new ReportNotFoundException("report"));
        if (!routingService.isInJurisdiction(actor, report.getPlace())) {
            throw new UnauthorizedAccessException("You are not authorized to access this report.");
        }
        return report;
    }

    private static void requireAuthority(User actor) {
        if (!(actor instanceof Authority authority) || !authority.hasPermission("review_report")) {
            throw new UnauthorizedAccessException("An authenticated authority is required for this action.");
        }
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

    private static AuthorityReportView toAuthorityView(Report report, Authority actor, int recurrenceCount) {
        String category;
        String offenderNotes = "";
        if (report instanceof IncidentReport incident) {
            category = incident.getCategory().name();
            offenderNotes = incident.getOffenderNotes(actor);
        } else if (report instanceof HazardReport hazard) {
            category = hazard.getHazardType().name();
        } else {
            category = report.getReportType().name();
        }
        return new AuthorityReportView(
                report.getReportId(),
                report.getReportType(),
                category,
                report.getDescription(),
                report.getPlace(),
                report.getCreatedAt(),
                report.getStatus(),
                report.getThreatLevel(),
                report.getThreatExplanation(),
                report.getPublicNotes(),
                report.getCorroborations(),
                report.getFlagCount(),
                recurrenceCount,
                offenderNotes);
    }
}

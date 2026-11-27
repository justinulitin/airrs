package com.airrs.service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.airrs.model.HazardReport;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentCluster;
import com.airrs.model.IncidentReport;
import com.airrs.model.Report;
import com.airrs.repository.ReportRepository;

/**
 * Finds recurring incident clusters and tabular hotspot counts using plain collections.
 */
@Service
public class PatternAnalyzer {

    public static final int WINDOW_DAYS = 30;
    public static final int CLUSTER_THRESHOLD = 3;

    private final ReportRepository reportRepository;

    public PatternAnalyzer(ReportRepository reportRepository) {
        this.reportRepository = Objects.requireNonNull(reportRepository, "Report repository must not be null.");
    }

    public List<IncidentCluster> detectClusters(List<Report> reports) {
        Objects.requireNonNull(reports, "Reports must not be null.");
        Map<String, List<Report>> byPlaceAndCategory = new HashMap<>();
        for (Report report : reports) {
            if (report instanceof IncidentReport incident) {
                String key = incident.getPlace() + "|" + incident.getCategory().name();
                byPlaceAndCategory.computeIfAbsent(key, ignored -> new ArrayList<>()).add(incident);
            }
        }

        List<IncidentCluster> clusters = new ArrayList<>();
        for (List<Report> group : byPlaceAndCategory.values()) {
            group.sort(Comparator.comparing(Report::getCreatedAt));
            addTimeWindowClusters(group, clusters);
        }
        clusters.sort(Comparator.comparing(IncidentCluster::getPlace)
                .thenComparing(cluster -> cluster.getCategory().name())
                .thenComparing(IncidentCluster::getFirstSeen));
        return List.copyOf(clusters);
    }

    public HotspotMatrix buildHotspotMatrix(List<Report> reports) {
        Objects.requireNonNull(reports, "Reports must not be null.");
        String[] places = reports.stream()
                .filter(Objects::nonNull)
                .map(Report::getPlace)
                .collect(Collectors.toCollection(TreeSet::new))
                .toArray(String[]::new);
        String[] categories = reports.stream()
                .filter(Objects::nonNull)
                .map(PatternAnalyzer::categoryLabel)
                .collect(Collectors.toCollection(TreeSet::new))
                .toArray(String[]::new);

        Map<String, Integer> placeIndexes = indexLabels(places);
        Map<String, Integer> categoryIndexes = indexLabels(categories);
        int[][] counts = new int[places.length][categories.length];
        for (Report report : reports) {
            if (report != null) {
                counts[placeIndexes.get(report.getPlace())][categoryIndexes.get(categoryLabel(report))]++;
            }
        }
        return new HotspotMatrix(places, categories, counts);
    }

    public HotspotMatrix buildHotspotMatrix() {
        return buildHotspotMatrix(reportRepository.findAll());
    }

    private static void addTimeWindowClusters(List<Report> sortedReports, List<IncidentCluster> clusters) {
        int start = 0;
        while (start < sortedReports.size()) {
            LocalDateTime firstSeen = sortedReports.get(start).getCreatedAt();
            LocalDateTime windowEnd = firstSeen.plusDays(WINDOW_DAYS);
            int end = start + 1;
            while (end < sortedReports.size()
                    && !sortedReports.get(end).getCreatedAt().isAfter(windowEnd)) {
                end++;
            }

            if (end - start >= CLUSTER_THRESHOLD) {
                List<Report> clusterReports = List.copyOf(sortedReports.subList(start, end));
                IncidentReport first = (IncidentReport) clusterReports.get(0);
                IncidentReport last = (IncidentReport) clusterReports.get(clusterReports.size() - 1);
                String summary = clusterReports.size() + " "
                        + first.getCategory().name() + " reports at " + first.getPlace() + ".";
                clusters.add(new IncidentCluster(
                        first.getPlace(),
                        first.getCategory(),
                        clusterReports,
                        first.getCreatedAt(),
                        last.getCreatedAt(),
                        summary));
                start = end;
            } else {
                start++;
            }
        }
    }

    private static String categoryLabel(Report report) {
        if (report instanceof IncidentReport incident) {
            return incident.getCategory().name();
        }
        if (report instanceof HazardReport hazard) {
            return "HAZARD_" + hazard.getHazardType().name();
        }
        return report.getReportType().name();
    }

    private static Map<String, Integer> indexLabels(String[] labels) {
        Map<String, Integer> indexes = new HashMap<>();
        for (int index = 0; index < labels.length; index++) {
            indexes.put(labels[index], index);
        }
        return indexes;
    }
}

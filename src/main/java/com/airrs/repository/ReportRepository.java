package com.airrs.repository;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Repository;

import com.airrs.model.HazardReport;
import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentReport;
import com.airrs.model.PublicNote;
import com.airrs.model.Report;
import com.airrs.model.ReportType;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.util.HashUtil;

/**
 * Keeps reports in memory for fast lookup and saves each report change to the shared JSON store.
 */
@Repository
public class ReportRepository {

    private static final System.Logger LOGGER = System.getLogger(ReportRepository.class.getName());

    private final AirrsDataStore dataStore;
    private final ArrayList<Report> reports = new ArrayList<>();
    private final HashMap<String, Report> byCodeHash = new HashMap<>();
    private final Map<String, AirrsDataStore.StoredReport> storedByReportId = new HashMap<>();

    public ReportRepository(AirrsDataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "AIRRS data store must not be null.");
        loadReports();
    }

    public synchronized Report save(Report report) {
        return save(report, null);
    }

    public synchronized Report save(Report report, String offenderNotes) {
        Objects.requireNonNull(report, "Report must not be null.");
        String codeHash = report.getCodeHashForPersistence();
        Report existingWithCode = byCodeHash.get(codeHash);
        if (existingWithCode != null && !existingWithCode.getReportId().equals(report.getReportId())) {
            throw new InvalidReportException("Tracking code is already assigned to another report.");
        }

        AirrsDataStore.StoredReport previous = storedByReportId.get(report.getReportId());
        AirrsDataStore.StoredReport stored = toStoredReport(
                report, codeHash, offenderNotes, previous);
        dataStore.saveReport(stored);

        reports.removeIf(existing -> existing.getReportId().equals(report.getReportId()));
        reports.add(report);
        byCodeHash.put(codeHash, report);
        storedByReportId.put(report.getReportId(), stored);
        return report;
    }

    public synchronized Report findByCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            throw new ReportNotFoundException("tracking code");
        }
        Report report = byCodeHash.get(HashUtil.sha256(rawCode));
        if (report == null) {
            throw new ReportNotFoundException("tracking code");
        }
        return report;
    }

    public synchronized Optional<Report> findById(String reportId) {
        if (reportId == null || reportId.isBlank()) {
            return Optional.empty();
        }
        return reports.stream()
                .filter(report -> report.getReportId().equals(reportId))
                .findFirst();
    }

    public synchronized List<Report> findAll() {
        return List.copyOf(reports);
    }

    public synchronized List<Report> filter(String category, String place, ThreatLevel level) {
        String normalizedCategory = normalize(category);
        String normalizedPlace = normalize(place);
        return reports.stream()
                .filter(report -> normalizedCategory == null
                        || categoryOf(report).equalsIgnoreCase(normalizedCategory))
                .filter(report -> normalizedPlace == null
                        || report.getPlace().toLowerCase(Locale.ROOT).contains(normalizedPlace))
                .filter(report -> level == null || report.getThreatLevel() == level)
                .toList();
    }

    private void loadReports() {
        try {
            for (AirrsDataStore.StoredReport stored : dataStore.reports()) {
                Report report = fromStoredReport(stored);
                Report duplicate = byCodeHash.putIfAbsent(stored.codeHash, report);
                if (duplicate != null) {
                    throw new InvalidReportException("JSON data contains duplicate tracking code hashes.");
                }
                reports.add(report);
                storedByReportId.put(report.getReportId(), stored);
            }
        } catch (IllegalArgumentException | InvalidReportException
                 | DateTimeParseException | NullPointerException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Stored reports are invalid; starting the report repository empty.");
            reports.clear();
            byCodeHash.clear();
            storedByReportId.clear();
            dataStore.clearReports();
        }
    }

    private static Report fromStoredReport(AirrsDataStore.StoredReport stored) {
        ReportType reportType = ReportType.valueOf(stored.reportType);
        LocalDateTime createdAt = LocalDateTime.parse(stored.createdAt);
        Report report;
        if (reportType == ReportType.INCIDENT) {
            report = new IncidentReport(
                    stored.reportId,
                    stored.codeHash,
                    stored.description,
                    stored.place,
                    createdAt,
                    IncidentCategory.valueOf(stored.category),
                    stored.offenderNotes);
        } else {
            report = new HazardReport(
                    stored.reportId,
                    stored.codeHash,
                    stored.description,
                    stored.place,
                    createdAt,
                    HazardType.valueOf(stored.hazardType));
        }
        report.restorePersistedState(
                Status.valueOf(stored.status),
                ThreatLevel.valueOf(stored.threatLevel),
                stored.threatExplanation,
                publicNotesFrom(stored, createdAt),
                stored.corroborations,
                stored.flagCount,
                stored.removed,
                stored.removedAt == null || stored.removedAt.isBlank()
                        ? null
                        : LocalDateTime.parse(stored.removedAt),
                new HashSet<>(stored.corroboratedSessionHashes),
                new HashSet<>(stored.flaggedSessionHashes));
        return report;
    }

    private static AirrsDataStore.StoredReport toStoredReport(
            Report report,
            String codeHash,
            String offenderNotes,
            AirrsDataStore.StoredReport previous) {
        AirrsDataStore.StoredReport stored = new AirrsDataStore.StoredReport();
        stored.reportId = report.getReportId();
        stored.codeHash = codeHash;
        stored.reportType = report.getReportType().name();
        stored.description = report.getDescription();
        stored.place = report.getPlace();
        stored.createdAt = report.getCreatedAt().toString();
        stored.status = report.getStatus().name();
        stored.threatLevel = report.getThreatLevel().name();
        if (report instanceof IncidentReport incident) {
            stored.category = incident.getCategory().name();
            stored.offenderNotes = offenderNotes != null
                    ? offenderNotes.trim()
                    : previous == null ? "" : previous.offenderNotes;
        } else if (report instanceof HazardReport hazard) {
            stored.hazardType = hazard.getHazardType().name();
        }
        stored.threatExplanation = new ArrayList<>(report.getThreatExplanation());
        List<PublicNote> publicNotes = report.getPublicNotes();
        stored.publicNotes = publicNotes.stream().map(PublicNote::text)
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        stored.publicNoteTimestamps = publicNotes.stream()
                .map(note -> note.createdAt().toString())
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        stored.corroboratedSessionHashes = new ArrayList<>(
                report.getCorroboratedSessionHashesForPersistence());
        stored.flaggedSessionHashes = new ArrayList<>(
                report.getFlaggedSessionHashesForPersistence());
        stored.corroborations = report.getCorroborations();
        stored.flagCount = report.getFlagCount();
        stored.removed = report.isRemoved();
        stored.removedAt = report.getRemovedAtForPersistence() == null
                ? null
                : report.getRemovedAtForPersistence().toString();
        return stored;
    }

    private static List<PublicNote> publicNotesFrom(
            AirrsDataStore.StoredReport stored,
            LocalDateTime reportCreatedAt) {
        List<String> texts = Objects.requireNonNull(stored.publicNotes, "Stored public notes must not be null.");
        List<String> timestamps = stored.publicNoteTimestamps == null
                ? List.of()
                : stored.publicNoteTimestamps;
        List<PublicNote> notes = new ArrayList<>(texts.size());
        for (int index = 0; index < texts.size(); index++) {
            String timestamp = index < timestamps.size() ? timestamps.get(index) : null;
            LocalDateTime createdAt = timestamp == null || timestamp.isBlank()
                    ? reportCreatedAt
                    : LocalDateTime.parse(timestamp);
            notes.add(new PublicNote(texts.get(index), createdAt));
        }
        return notes;
    }

    private static String categoryOf(Report report) {
        if (report instanceof IncidentReport incident) {
            return incident.getCategory().name();
        }
        if (report instanceof HazardReport hazard) {
            return hazard.getHazardType().name();
        }
        return report.getReportType().name();
    }

    private static String normalize(String value) {
        return value == null || value.isBlank() ? null : value.trim().toLowerCase(Locale.ROOT);
    }
}

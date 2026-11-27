package com.airrs.repository;

import java.time.DateTimeException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Repository;

import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentCluster;
import com.airrs.model.RecurrenceAlert;

/**
 * Keeps recurrence alerts in memory and persists them through the shared JSON data store.
 */
@Repository
public class AlertRepository {

    private static final System.Logger LOGGER = System.getLogger(AlertRepository.class.getName());

    private final AirrsDataStore dataStore;
    private final ArrayList<RecurrenceAlert> alerts = new ArrayList<>();
    private final Map<String, RecurrenceAlert> byCluster = new HashMap<>();

    public AlertRepository(AirrsDataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "AIRRS data store must not be null.");
        loadAlerts();
    }

    public synchronized RecurrenceAlert saveOrUpdate(IncidentCluster cluster, String summary) {
        Objects.requireNonNull(cluster, "Incident cluster must not be null.");
        String validatedSummary = requireText(summary, "Alert summary");
        String key = clusterKey(cluster.getPlace(), cluster.getCategory(), cluster.getFirstSeen());
        RecurrenceAlert existing = byCluster.get(key);
        RecurrenceAlert updated = existing == null
                ? new RecurrenceAlert(
                        UUID.randomUUID().toString(),
                        cluster.getPlace(),
                        cluster.getCategory(),
                        cluster.getReports().size(),
                        cluster.getFirstSeen(),
                        cluster.getLastSeen(),
                        validatedSummary,
                        LocalDateTime.now(),
                        false)
                : existing.updateCluster(cluster, validatedSummary);

        dataStore.saveAlert(toStoredAlert(updated));
        if (existing != null) {
            alerts.removeIf(alert -> alert.getAlertId().equals(existing.getAlertId()));
        }
        alerts.add(updated);
        byCluster.put(key, updated);
        return updated;
    }

    public synchronized List<RecurrenceAlert> findAll() {
        return alerts.stream()
                .sorted(Comparator.comparing(RecurrenceAlert::getCreatedAt).reversed())
                .toList();
    }

    private void loadAlerts() {
        try {
            for (AirrsDataStore.StoredAlert stored : dataStore.alerts()) {
                RecurrenceAlert alert = fromStoredAlert(stored);
                String key = clusterKey(alert.getPlace(), alert.getCategory(), alert.getWindowStart());
                if (byCluster.putIfAbsent(key, alert) != null) {
                    throw new IllegalArgumentException("Stored data contains duplicate recurrence alerts.");
                }
                alerts.add(alert);
            }
        } catch (IllegalArgumentException | NullPointerException | DateTimeException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Stored recurrence alerts are invalid; starting the alert repository empty.");
            alerts.clear();
            byCluster.clear();
            dataStore.clearAlerts();
        }
    }

    private static RecurrenceAlert fromStoredAlert(AirrsDataStore.StoredAlert stored) {
        return new RecurrenceAlert(
                stored.alertId,
                stored.place,
                IncidentCategory.valueOf(stored.category),
                stored.count,
                LocalDateTime.parse(stored.windowStart),
                LocalDateTime.parse(stored.windowEnd),
                stored.summary,
                LocalDateTime.parse(stored.createdAt),
                stored.acknowledged);
    }

    private static AirrsDataStore.StoredAlert toStoredAlert(RecurrenceAlert alert) {
        AirrsDataStore.StoredAlert stored = new AirrsDataStore.StoredAlert();
        stored.alertId = alert.getAlertId();
        stored.place = alert.getPlace();
        stored.category = alert.getCategory().name();
        stored.count = alert.getCount();
        stored.windowStart = alert.getWindowStart().toString();
        stored.windowEnd = alert.getWindowEnd().toString();
        stored.summary = alert.getSummary();
        stored.createdAt = alert.getCreatedAt().toString();
        stored.acknowledged = alert.isAcknowledged();
        return stored;
    }

    private static String clusterKey(String place, IncidentCategory category, LocalDateTime windowStart) {
        return place + "|" + category.name() + "|" + windowStart;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

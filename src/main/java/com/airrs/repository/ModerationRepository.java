package com.airrs.repository;

import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import org.springframework.stereotype.Repository;

import com.airrs.model.ModerationAction;
import com.airrs.model.ModeratedContentType;
import com.airrs.model.ModerationDecision;

/**
 * Persists administrator moderation decisions separately from active public content.
 */
@Repository
public class ModerationRepository {

    private static final System.Logger LOGGER = System.getLogger(ModerationRepository.class.getName());

    private final AirrsDataStore dataStore;
    private final ArrayList<ModerationDecision> decisions = new ArrayList<>();
    private final Map<String, ModerationDecision> byDecisionId = new HashMap<>();

    public ModerationRepository(AirrsDataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "AIRRS data store must not be null.");
        loadDecisions();
    }

    public synchronized ModerationDecision save(ModerationDecision decision) {
        Objects.requireNonNull(decision, "Moderation decision must not be null.");
        AirrsDataStore.StoredModerationDecision stored = toStoredDecision(decision);
        dataStore.saveModerationDecision(stored);
        decisions.removeIf(existing -> existing.decisionId().equals(decision.decisionId()));
        decisions.add(decision);
        byDecisionId.put(decision.decisionId(), decision);
        return decision;
    }

    public synchronized List<ModerationDecision> findAll() {
        return decisions.stream()
                .sorted(Comparator.comparing(ModerationDecision::createdAt).reversed())
                .toList();
    }

    private void loadDecisions() {
        try {
            for (AirrsDataStore.StoredModerationDecision stored : dataStore.moderationDecisions()) {
                ModerationDecision decision = fromStoredDecision(stored);
                if (byDecisionId.putIfAbsent(decision.decisionId(), decision) != null) {
                    throw new IllegalArgumentException("JSON data contains duplicate moderation decision IDs.");
                }
                decisions.add(decision);
            }
        } catch (IllegalArgumentException | NullPointerException | DateTimeParseException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Stored moderation decisions are invalid; starting the audit repository empty.");
            decisions.clear();
            byDecisionId.clear();
            dataStore.clearModerationDecisions();
        }
    }

    private static ModerationDecision fromStoredDecision(AirrsDataStore.StoredModerationDecision stored) {
        return new ModerationDecision(
                stored.decisionId,
                stored.targetId,
                ModeratedContentType.valueOf(stored.targetType),
                ModerationAction.valueOf(stored.action),
                stored.reason,
                stored.moderatorId,
                LocalDateTime.parse(stored.createdAt));
    }

    private static AirrsDataStore.StoredModerationDecision toStoredDecision(ModerationDecision decision) {
        AirrsDataStore.StoredModerationDecision stored = new AirrsDataStore.StoredModerationDecision();
        stored.decisionId = decision.decisionId();
        stored.targetId = decision.targetId();
        stored.targetType = decision.targetType().name();
        stored.action = decision.action().name();
        stored.reason = decision.reason();
        stored.moderatorId = decision.moderatorId();
        stored.createdAt = decision.createdAt().toString();
        return stored;
    }
}

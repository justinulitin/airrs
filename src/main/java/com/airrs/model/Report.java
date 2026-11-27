package com.airrs.model;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;

import com.airrs.model.exception.InvalidReportException;

/**
 * Holds shared report state and privacy-safe operations so report types can specialize scoring.
 */
public abstract class Report {

    private static final Pattern SHA_256_HASH = Pattern.compile("^[a-fA-F0-9]{64}$");

    private final String reportId;
    private final String codeHash;
    private final String description;
    private final String place;
    private final LocalDateTime createdAt;
    private Status status;
    private ThreatLevel threatLevel;
    private final List<String> threatExplanation;
    private final List<PublicNote> publicNotes;
    private int corroborations;
    private int flagCount;
    private boolean removed;
    private LocalDateTime removedAt;
    private final Set<String> corroboratedSessionHashes;
    private final Set<String> flaggedSessionHashes;

    protected Report(
            String reportId,
            String codeHash,
            String description,
            String place,
            LocalDateTime createdAt) {
        this.reportId = requireText(reportId, "Report ID");
        if (codeHash == null || !SHA_256_HASH.matcher(codeHash).matches()) {
            throw new InvalidReportException("Tracking code hash must be a 64-character SHA-256 hash.");
        }
        this.codeHash = codeHash.toLowerCase(Locale.ROOT);
        this.description = validateDescription(description);
        this.place = requireText(place, "Place");
        this.createdAt = Objects.requireNonNull(createdAt, "Creation time must not be null.");
        this.status = Status.RECEIVED;
        this.threatLevel = ThreatLevel.LOW;
        this.threatExplanation = new ArrayList<>(List.of("Initial assessment is pending."));
        this.publicNotes = new ArrayList<>();
        this.corroboratedSessionHashes = new HashSet<>();
        this.flaggedSessionHashes = new HashSet<>();
    }

    public abstract int getBaseScore();

    public abstract ReportType getReportType();

    protected abstract String getPublicCategory();

    public final synchronized void addCorroboration(String sessionToken) {
        String sessionHash = hashSessionToken(sessionToken);
        if (!corroboratedSessionHashes.add(sessionHash)) {
            throw new InvalidReportException("This anonymous session has already corroborated this report.");
        }
        corroborations++;
    }

    public final synchronized void flag(String sessionToken) {
        if (removed) {
            throw new InvalidReportException("A removed report cannot receive new flags.");
        }
        String sessionHash = hashSessionToken(sessionToken);
        if (!flaggedSessionHashes.add(sessionHash)) {
            throw new InvalidReportException("This anonymous session has already flagged this report.");
        }
        flagCount++;
    }

    public final PublicReportView getPublicView() {
        List<PublicNote> visibleNotes = new ArrayList<>(publicNotes);
        Status visibleStatus = status;
        if (removed) {
            visibleStatus = Status.DISMISSED;
            if (visibleNotes.stream().noneMatch(note -> note.text().equals("Removed after moderation"))) {
                visibleNotes.add(new PublicNote(
                        "Removed after moderation",
                        removedAt == null ? createdAt : removedAt));
            }
        }
        return new PublicReportView(
                reportId,
                getReportType(),
                getPublicCategory(),
                description,
                place,
                createdAt,
                visibleStatus,
                threatLevel,
                threatExplanation,
                visibleNotes,
                corroborations,
                flagCount,
                removed);
    }

    public final String getReportId() {
        return reportId;
    }

    public final String getDescription() {
        return description;
    }

    public final String getPlace() {
        return place;
    }

    public final LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public final Status getStatus() {
        return status;
    }

    public final ThreatLevel getThreatLevel() {
        return threatLevel;
    }

    public final List<String> getThreatExplanation() {
        return List.copyOf(threatExplanation);
    }

    public final List<PublicNote> getPublicNotes() {
        return List.copyOf(publicNotes);
    }

    public final int getCorroborations() {
        return corroborations;
    }

    public final int getFlagCount() {
        return flagCount;
    }

    public final boolean isRemoved() {
        return removed;
    }

    public final LocalDateTime getRemovedAtForPersistence() {
        return removedAt;
    }

    public final String getCodeHashForPersistence() {
        return codeHash;
    }

    public final Set<String> getCorroboratedSessionHashesForPersistence() {
        return Set.copyOf(corroboratedSessionHashes);
    }

    public final Set<String> getFlaggedSessionHashesForPersistence() {
        return Set.copyOf(flaggedSessionHashes);
    }

    public final void applyClassification(ThreatLevel level, List<String> explanation) {
        ThreatLevel validatedLevel = Objects.requireNonNull(level, "Threat level must not be null.");
        List<String> validatedExplanation = validateTextList(explanation, "Threat explanation");
        threatLevel = validatedLevel;
        threatExplanation.clear();
        threatExplanation.addAll(validatedExplanation);
    }

    public final void restorePersistedState(
            Status restoredStatus,
            ThreatLevel restoredThreatLevel,
            List<String> restoredExplanation,
            List<PublicNote> restoredPublicNotes,
            int restoredCorroborations,
            int restoredFlagCount,
            boolean restoredRemoved,
            LocalDateTime restoredRemovedAt,
            Set<String> restoredCorroboratedSessionHashes,
            Set<String> restoredFlaggedSessionHashes) {
        Objects.requireNonNull(
                restoredCorroboratedSessionHashes, "Persisted corroboration hashes must not be null.");
        Objects.requireNonNull(restoredFlaggedSessionHashes, "Persisted flag hashes must not be null.");
        if (restoredCorroborations < 0 || restoredFlagCount < 0
                || restoredCorroborations < restoredCorroboratedSessionHashes.size()) {
            throw new InvalidReportException("Persisted report counts are invalid.");
        }
        Status validatedStatus = Objects.requireNonNull(restoredStatus, "Status must not be null.");
        ThreatLevel validatedLevel = Objects.requireNonNull(restoredThreatLevel, "Threat level must not be null.");
        List<String> validatedExplanation = validateTextList(restoredExplanation, "Threat explanation");
        List<PublicNote> validatedNotes = validatePublicNotes(restoredPublicNotes);
        Set<String> validatedCorroboratedHashes = validateHashes(restoredCorroboratedSessionHashes);
        Set<String> validatedFlaggedHashes = validateHashes(restoredFlaggedSessionHashes);
        status = validatedStatus;
        threatLevel = validatedLevel;
        threatExplanation.clear();
        threatExplanation.addAll(validatedExplanation);
        publicNotes.clear();
        publicNotes.addAll(validatedNotes);
        corroborations = restoredCorroborations;
        flagCount = restoredFlagCount;
        removed = restoredRemoved;
        removedAt = restoredRemoved ? (restoredRemovedAt == null ? createdAt : restoredRemovedAt) : null;
        corroboratedSessionHashes.clear();
        corroboratedSessionHashes.addAll(validatedCorroboratedHashes);
        flaggedSessionHashes.clear();
        flaggedSessionHashes.addAll(validatedFlaggedHashes);
    }

    final void changeStatus(Status newStatus) {
        status = Objects.requireNonNull(newStatus, "Status must not be null.");
    }

    final void overrideThreatLevel(ThreatLevel newThreatLevel, String reason) {
        ThreatLevel validatedLevel = Objects.requireNonNull(newThreatLevel, "Threat level must not be null.");
        String validatedReason = requireText(reason, "Threat level override reason");
        threatLevel = validatedLevel;
        threatExplanation.add(validatedReason);
    }

    final void addPublicNote(String note) {
        publicNotes.add(new PublicNote(requireText(note, "Public note"), LocalDateTime.now()));
    }

    final void setRemoved(boolean value) {
        if (value && !removed) {
            removedAt = LocalDateTime.now();
        } else if (!value) {
            removedAt = null;
        }
        removed = value;
    }

    final void clearFlags() {
        flagCount = 0;
    }

    private static String hashSessionToken(String sessionToken) {
        String token = requireText(sessionToken, "Anonymous session token");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(token.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is unavailable.", exception);
        }
    }

    private static String validateDescription(String description) {
        if (description == null || description.trim().length() < 20) {
            throw new InvalidReportException("Report description must contain at least 20 characters.");
        }
        if (description.trim().length() > 1000) {
            throw new InvalidReportException("Report description must not exceed 1000 characters.");
        }
        return description.trim();
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidReportException(fieldName + " must not be blank.");
        }
        return value.trim();
    }

    private static List<String> validateTextList(List<String> values, String fieldName) {
        if (values == null || values.isEmpty()) {
            throw new InvalidReportException(fieldName + " must contain at least one entry.");
        }
        List<String> validated = new ArrayList<>(values.size());
        for (String value : values) {
            validated.add(requireText(value, fieldName));
        }
        return validated;
    }

    private static List<PublicNote> validatePublicNotes(List<PublicNote> values) {
        if (values == null) {
            throw new InvalidReportException("Public note list must not be null.");
        }
        List<PublicNote> validated = new ArrayList<>(values.size());
        for (PublicNote value : values) {
            validated.add(Objects.requireNonNull(value, "Public note must not be null."));
        }
        return validated;
    }

    private static Set<String> validateHashes(Set<String> hashes) {
        Objects.requireNonNull(hashes, "Persisted session hashes must not be null.");
        for (String hash : hashes) {
            if (hash == null || !SHA_256_HASH.matcher(hash).matches()) {
                throw new InvalidReportException("Persisted session hash is not a SHA-256 hash.");
            }
        }
        return Set.copyOf(hashes);
    }
}

package com.airrs.repository;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Function;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Repository;

import com.fasterxml.jackson.databind.ObjectMapper;

/**
 * Shares one JSON document across repositories so each persisted change keeps other data intact.
 */
@Repository
public class AirrsDataStore {

    private static final System.Logger LOGGER = System.getLogger(AirrsDataStore.class.getName());

    private final Path dataFile;
    private final ObjectMapper objectMapper;
    private DataFile data;

    public AirrsDataStore() {
        this(Path.of(System.getProperty("user.home"), "airrs-data", "airrs-data.json"));
    }

    @Autowired
    public AirrsDataStore(@Value("${airrs.data.file}") String dataFile) {
        this(Path.of(dataFile));
    }

    public AirrsDataStore(Path dataFile) {
        this.dataFile = Objects.requireNonNull(dataFile, "Data file path must not be null.")
                .toAbsolutePath().normalize();
        this.objectMapper = new ObjectMapper();
        LOGGER.log(System.Logger.Level.INFO, "AIRRS data file path: {0}", this.dataFile);
        this.data = load();
    }

    public synchronized List<StoredReport> reports() {
        return data.reports.stream().map(StoredReport::copy).toList();
    }

    public synchronized List<StoredUser> users() {
        return data.users.stream().map(StoredUser::copy).toList();
    }

    public synchronized List<StoredComment> comments() {
        return data.comments.stream().map(StoredComment::copy).toList();
    }

    public synchronized List<StoredAlert> alerts() {
        return data.alerts.stream().map(StoredAlert::copy).toList();
    }

    public synchronized List<StoredModerationDecision> moderationDecisions() {
        return data.moderationDecisions.stream().map(StoredModerationDecision::copy).toList();
    }

    public synchronized boolean isEmpty() {
        return data.reports.isEmpty()
                && data.users.isEmpty()
                && data.comments.isEmpty()
                && data.alerts.isEmpty()
                && data.moderationDecisions.isEmpty();
    }

    public synchronized void saveReport(StoredReport report) {
        Objects.requireNonNull(report, "Stored report must not be null.");
        persistMutation(() -> {
            data.reports.removeIf(existing -> existing == null
                    || Objects.equals(existing.reportId, report.reportId));
            data.reports.add(report.copy());
        });
    }

    public synchronized void saveUser(StoredUser user) {
        Objects.requireNonNull(user, "Stored user must not be null.");
        persistMutation(() -> {
            data.users.removeIf(existing -> existing == null
                    || Objects.equals(existing.userId, user.userId));
            data.users.add(user.copy());
        });
    }

    public synchronized void saveComment(StoredComment comment) {
        Objects.requireNonNull(comment, "Stored comment must not be null.");
        persistMutation(() -> {
            data.comments.removeIf(existing -> existing == null
                    || Objects.equals(existing.commentId, comment.commentId));
            data.comments.add(comment.copy());
        });
    }

    public synchronized void saveAlert(StoredAlert alert) {
        Objects.requireNonNull(alert, "Stored alert must not be null.");
        persistMutation(() -> {
            data.alerts.removeIf(existing -> existing == null
                    || Objects.equals(existing.alertId, alert.alertId));
            data.alerts.add(alert.copy());
        });
    }

    public synchronized void saveModerationDecision(StoredModerationDecision decision) {
        Objects.requireNonNull(decision, "Moderation decision must not be null.");
        persistMutation(() -> {
            data.moderationDecisions.removeIf(existing -> existing == null
                    || Objects.equals(existing.decisionId, decision.decisionId));
            data.moderationDecisions.add(decision.copy());
        });
    }

    public synchronized void clearReports() {
        data.reports.clear();
        persistAfterInvalidData("report");
    }

    public synchronized void clearUsers() {
        data.users.clear();
        persistAfterInvalidData("user");
    }

    public synchronized void clearComments() {
        data.comments.clear();
        persistAfterInvalidData("comment");
    }

    public synchronized void clearAlerts() {
        data.alerts.clear();
        persistAfterInvalidData("alert");
    }

    public synchronized void clearModerationDecisions() {
        data.moderationDecisions.clear();
        persistAfterInvalidData("moderation decision");
    }

    private DataFile load() {
        if (Files.isDirectory(dataFile)) {
            LOGGER.log(System.Logger.Level.ERROR,
                    "Configured AIRRS data path is a directory, not a file: {0}", dataFile);
            return new DataFile();
        }
        if (!Files.exists(dataFile)) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "AIRRS data file is missing at {0}; starting with empty data.", dataFile);
            return new DataFile();
        }
        try {
            DataFile loaded = objectMapper.readValue(dataFile.toFile(), DataFile.class);
            if (loaded == null || loaded.reports == null || loaded.users == null || loaded.comments == null) {
                LOGGER.log(System.Logger.Level.WARNING,
                        "AIRRS data file has an invalid structure; starting with empty data.");
                return new DataFile();
            }
            if (loaded.alerts == null) {
                loaded.alerts = new ArrayList<>();
            }
            if (loaded.moderationDecisions == null) {
                loaded.moderationDecisions = new ArrayList<>();
            }
            return loaded;
        } catch (IOException exception) {
            Throwable rootCause = rootCause(exception);
            LOGGER.log(System.Logger.Level.WARNING,
                    "AIRRS data file at {0} could not be read; starting with empty data ({1}: {2}).",
                    dataFile,
                    rootCause.getClass().getSimpleName(),
                    rootCause.getMessage());
            return new DataFile();
        }
    }

    private void persistMutation(Runnable mutation) {
        DataFile previous = copyData(data);
        try {
            mutation.run();
            persist();
        } catch (RuntimeException exception) {
            data = previous;
            throw exception;
        }
    }

    private void persist() {
        Path parent = dataFile.getParent();
        Path temporaryFile = null;
        try {
            if (dataFile.getFileName() == null) {
                throw new IOException("Configured AIRRS data path does not name a file.");
            }
            if (Files.isDirectory(dataFile)) {
                throw new IOException("Configured AIRRS data path is a directory, not a file.");
            }
            if (parent == null) {
                throw new IOException("Configured AIRRS data file has no parent directory.");
            }
            Files.createDirectories(parent);
            byte[] serializedData = objectMapper.writerWithDefaultPrettyPrinter().writeValueAsBytes(data);
            temporaryFile = Files.createTempFile(parent, "airrs-data-", ".tmp");
            Files.write(
                    temporaryFile,
                    serializedData,
                    StandardOpenOption.TRUNCATE_EXISTING,
                    StandardOpenOption.WRITE);
            try {
                Files.move(temporaryFile, dataFile,
                        StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
            } catch (IOException atomicMoveException) {
                try {
                    Files.write(
                            dataFile,
                            serializedData,
                            StandardOpenOption.CREATE,
                            StandardOpenOption.TRUNCATE_EXISTING,
                            StandardOpenOption.WRITE);
                    LOGGER.log(System.Logger.Level.WARNING,
                            "Atomic replacement failed for {0}; data was saved using a direct write.",
                            dataFile);
                } catch (IOException fallbackException) {
                    fallbackException.addSuppressed(atomicMoveException);
                    throw fallbackException;
                }
            }
        } catch (IOException exception) {
            Throwable rootCause = rootCause(exception);
            throw new DataStoreException(
                    "Could not save AIRRS data to " + dataFile + ": "
                            + rootCause.getClass().getSimpleName() + ": " + rootCause.getMessage(),
                    exception);
        } finally {
            if (temporaryFile != null) {
                try {
                    Files.deleteIfExists(temporaryFile);
                } catch (IOException exception) {
                    LOGGER.log(System.Logger.Level.WARNING,
                            "Could not remove temporary AIRRS data file {0}: {1}",
                            temporaryFile,
                            exception.getMessage());
                }
            }
        }
    }

    private void persistAfterInvalidData(String dataType) {
        try {
            persist();
        } catch (IllegalStateException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Invalid stored {0} data was cleared in memory, but {1}.",
                    dataType,
                    exception.getMessage());
        }
    }

    private static DataFile copyData(DataFile source) {
        DataFile copy = new DataFile();
        copy.reports = copyEntries(source.reports, StoredReport::copy);
        copy.users = copyEntries(source.users, StoredUser::copy);
        copy.comments = copyEntries(source.comments, StoredComment::copy);
        copy.alerts = copyEntries(source.alerts, StoredAlert::copy);
        copy.moderationDecisions = copyEntries(source.moderationDecisions, StoredModerationDecision::copy);
        return copy;
    }

    private static <T> ArrayList<T> copyEntries(List<T> entries, Function<T, T> copier) {
        ArrayList<T> copies = new ArrayList<>(entries.size());
        for (T entry : entries) {
            copies.add(entry == null ? null : copier.apply(entry));
        }
        return copies;
    }

    private static Throwable rootCause(Throwable exception) {
        Throwable cause = exception;
        while (cause.getCause() != null && cause.getCause() != cause) {
            cause = cause.getCause();
        }
        return cause;
    }

    /**
     * Identifies a persistence failure so startup seeding can log it without hiding other errors.
     */
    public static final class DataStoreException extends IllegalStateException {
        private static final long serialVersionUID = 1L;

        public DataStoreException(String message, Throwable cause) {
            super(message, cause);
        }
    }

    /**
     * Holds the serializable top-level sections so repository data shares one stable JSON shape.
     */
    public static final class DataFile {
        public List<StoredReport> reports = new ArrayList<>();
        public List<StoredUser> users = new ArrayList<>();
        public List<StoredComment> comments = new ArrayList<>();
        public List<StoredAlert> alerts = new ArrayList<>();
        public List<StoredModerationDecision> moderationDecisions = new ArrayList<>();
    }

    /**
     * Stores report fields in JSON without ever persisting a raw tracking code or session token.
     */
    public static final class StoredReport {
        public String reportId;
        public String codeHash;
        public String reportType;
        public String description;
        public String place;
        public String createdAt;
        public String status;
        public String threatLevel;
        public String category;
        public String hazardType;
        public String offenderNotes;
        public List<String> threatExplanation = new ArrayList<>();
        public List<String> publicNotes = new ArrayList<>();
        public List<String> publicNoteTimestamps = new ArrayList<>();
        public List<String> corroboratedSessionHashes = new ArrayList<>();
        public List<String> flaggedSessionHashes = new ArrayList<>();
        public int corroborations;
        public int flagCount;
        public boolean removed;
        public String removedAt;

        public StoredReport() {
        }

        private StoredReport copy() {
            StoredReport copy = new StoredReport();
            copy.reportId = reportId;
            copy.codeHash = codeHash;
            copy.reportType = reportType;
            copy.description = description;
            copy.place = place;
            copy.createdAt = createdAt;
            copy.status = status;
            copy.threatLevel = threatLevel;
            copy.category = category;
            copy.hazardType = hazardType;
            copy.offenderNotes = offenderNotes;
            copy.threatExplanation = new ArrayList<>(threatExplanation);
            copy.publicNotes = new ArrayList<>(publicNotes);
            copy.publicNoteTimestamps = new ArrayList<>(publicNoteTimestamps);
            copy.corroboratedSessionHashes = new ArrayList<>(corroboratedSessionHashes);
            copy.flaggedSessionHashes = new ArrayList<>(flaggedSessionHashes);
            copy.corroborations = corroborations;
            copy.flagCount = flagCount;
            copy.removed = removed;
            copy.removedAt = removedAt;
            return copy;
        }
    }

    /**
     * Stores recurrence alert details so authorities can review alerts after an application restart.
     */
    public static final class StoredAlert {
        public String alertId;
        public String place;
        public String category;
        public int count;
        public String windowStart;
        public String windowEnd;
        public String summary;
        public String createdAt;
        public boolean acknowledged;

        public StoredAlert() {
        }

        private StoredAlert copy() {
            StoredAlert copy = new StoredAlert();
            copy.alertId = alertId;
            copy.place = place;
            copy.category = category;
            copy.count = count;
            copy.windowStart = windowStart;
            copy.windowEnd = windowEnd;
            copy.summary = summary;
            copy.createdAt = createdAt;
            copy.acknowledged = acknowledged;
            return copy;
        }
    }

    /**
     * Stores only a staff user's BCrypt password hash alongside the account's role details.
     */
    public static final class StoredUser {
        public String userId;
        public String username;
        public String passwordHash;
        public String role;
        public String agency;
        public String jurisdiction;
        public boolean enabled = true;

        public StoredUser() {
        }

        private StoredUser copy() {
            StoredUser copy = new StoredUser();
            copy.userId = userId;
            copy.username = username;
            copy.passwordHash = passwordHash;
            copy.role = role;
            copy.agency = agency;
            copy.jurisdiction = jurisdiction;
            copy.enabled = enabled;
            return copy;
        }
    }

    /**
     * Stores each comment's owning report, text, and accumulated moderation flags.
     */
    public static final class StoredComment {
        public String commentId;
        public String reportId;
        public String text;
        public int flagCount;
        public boolean removed;

        public StoredComment() {
        }

        private StoredComment copy() {
            StoredComment copy = new StoredComment();
            copy.commentId = commentId;
            copy.reportId = reportId;
            copy.text = text;
            copy.flagCount = flagCount;
            copy.removed = removed;
            return copy;
        }
    }

    /**
     * Stores an admin's keep/remove decision separately from the moderated public content.
     */
    public static final class StoredModerationDecision {
        public String decisionId;
        public String targetId;
        public String targetType;
        public String action;
        public String reason;
        public String moderatorId;
        public String createdAt;

        public StoredModerationDecision() {
        }

        private StoredModerationDecision copy() {
            StoredModerationDecision copy = new StoredModerationDecision();
            copy.decisionId = decisionId;
            copy.targetId = targetId;
            copy.targetType = targetType;
            copy.action = action;
            copy.reason = reason;
            copy.moderatorId = moderatorId;
            copy.createdAt = createdAt;
            return copy;
        }
    }
}

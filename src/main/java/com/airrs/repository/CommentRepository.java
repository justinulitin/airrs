package com.airrs.repository;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.springframework.stereotype.Repository;

import com.airrs.model.Comment;

/**
 * Keeps comments and their moderation counts in memory and the shared JSON data file.
 */
@Repository
public class CommentRepository {

    private static final System.Logger LOGGER = System.getLogger(CommentRepository.class.getName());

    private final AirrsDataStore dataStore;
    private final ArrayList<Comment> comments = new ArrayList<>();
    private final HashMap<String, Comment> byCommentId = new HashMap<>();

    public CommentRepository(AirrsDataStore dataStore) {
        this.dataStore = Objects.requireNonNull(dataStore, "AIRRS data store must not be null.");
        loadComments();
    }

    public synchronized Comment save(Comment comment) {
        Objects.requireNonNull(comment, "Comment must not be null.");
        AirrsDataStore.StoredComment stored = new AirrsDataStore.StoredComment();
        stored.commentId = comment.getCommentId();
        stored.reportId = comment.getReportId();
        stored.text = comment.getText();
        stored.flagCount = comment.getFlagCount();
        stored.removed = comment.isRemoved();
        dataStore.saveComment(stored);

        comments.removeIf(existing -> existing.getCommentId().equals(comment.getCommentId()));
        comments.add(comment);
        byCommentId.put(comment.getCommentId(), comment);
        return comment;
    }

    public synchronized Optional<Comment> findById(String commentId) {
        if (commentId == null || commentId.isBlank()) {
            return Optional.empty();
        }
        return Optional.ofNullable(byCommentId.get(commentId));
    }

    public synchronized List<Comment> findByReportId(String reportId) {
        if (reportId == null || reportId.isBlank()) {
            return List.of();
        }
        return comments.stream()
                .filter(comment -> comment.getReportId().equals(reportId))
                .toList();
    }

    public synchronized List<Comment> findAll() {
        return List.copyOf(comments);
    }

    public synchronized List<Comment> findFlagged() {
        return comments.stream()
                .filter(comment -> comment.getFlagCount() > 0 && !comment.isRemoved())
                .toList();
    }

    private void loadComments() {
        try {
            for (AirrsDataStore.StoredComment stored : dataStore.comments()) {
                Comment comment = new Comment(
                        stored.commentId, stored.reportId, stored.text, stored.flagCount, stored.removed);
                if (byCommentId.putIfAbsent(comment.getCommentId(), comment) != null) {
                    throw new IllegalArgumentException("JSON data contains duplicate comment IDs.");
                }
                comments.add(comment);
            }
        } catch (IllegalArgumentException | NullPointerException exception) {
            LOGGER.log(System.Logger.Level.WARNING,
                    "Stored comments are invalid; starting the comment repository empty.");
            comments.clear();
            byCommentId.clear();
            dataStore.clearComments();
        }
    }
}

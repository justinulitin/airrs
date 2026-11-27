package com.airrs.model;

import com.airrs.model.exception.InvalidReportException;

/**
 * Holds a public comment and its moderation flag count separately from reports.
 */
public class Comment {

    private final String commentId;
    private final String reportId;
    private final String text;
    private int flagCount;
    private boolean removed;

    public Comment(String commentId, String reportId, String text) {
        this(commentId, reportId, text, 0);
    }

    public Comment(String commentId, String reportId, String text, int flagCount) {
        this(commentId, reportId, text, flagCount, false);
    }

    public Comment(String commentId, String reportId, String text, int flagCount, boolean removed) {
        this.commentId = requireText(commentId, "Comment ID");
        this.reportId = requireText(reportId, "Report ID");
        this.text = requireText(text, "Comment text");
        if (flagCount < 0) {
            throw new IllegalArgumentException("Flag count must not be negative.");
        }
        this.flagCount = flagCount;
        this.removed = removed;
    }

    public void flag() {
        if (removed) {
            throw new InvalidReportException("A removed comment cannot receive new flags.");
        }
        flagCount++;
    }

    public String getCommentId() {
        return commentId;
    }

    public String getReportId() {
        return reportId;
    }

    public String getText() {
        return text;
    }

    public int getFlagCount() {
        return flagCount;
    }

    public boolean isRemoved() {
        return removed;
    }

    void clearFlags() {
        flagCount = 0;
    }

    void setRemoved(boolean value) {
        removed = value;
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

package com.airrs.model;

import java.util.Locale;
import java.util.Objects;

import com.airrs.model.exception.InvalidReportException;

/**
 * Represents a staff administrator who moderates posts and manages responder accounts.
 */
public class Admin extends User {

    public Admin(String userId, String username, String passwordHash) {
        super(userId, username, passwordHash, Role.ADMIN);
    }

    @Override
    public boolean hasPermission(String action) {
        if (!isAuthenticated() || action == null) {
            return false;
        }
        return switch (action.trim().toLowerCase(Locale.ROOT)) {
            case "review_flagged_post", "remove_post", "keep_post",
                    "create_authority_account", "manage_authority_account" -> true;
            default -> false;
        };
    }

    public PublicReportView reviewFlaggedPost(Report report) {
        requirePermission("review_flagged_post");
        Report post = Objects.requireNonNull(report, "Report must not be null.");
        if (post.getFlagCount() == 0) {
            throw new InvalidReportException("Only flagged reports can be reviewed as flagged posts.");
        }
        return post.getPublicView();
    }

    public void removePost(Report report) {
        requirePermission("remove_post");
        Report post = Objects.requireNonNull(report, "Report must not be null.");
        requireFlagged(post.getFlagCount());
        post.clearFlags();
        post.setRemoved(true);
    }

    public void keepPost(Report report) {
        requirePermission("keep_post");
        Report post = Objects.requireNonNull(report, "Report must not be null.");
        requireFlagged(post.getFlagCount());
        if (post.isRemoved()) {
            throw new InvalidReportException("A removed report cannot be kept from the active queue.");
        }
        post.clearFlags();
    }

    public void removePost(Comment comment) {
        requirePermission("remove_post");
        Comment post = Objects.requireNonNull(comment, "Comment must not be null.");
        requireFlagged(post.getFlagCount());
        post.clearFlags();
        post.setRemoved(true);
    }

    public void keepPost(Comment comment) {
        requirePermission("keep_post");
        Comment post = Objects.requireNonNull(comment, "Comment must not be null.");
        requireFlagged(post.getFlagCount());
        if (post.isRemoved()) {
            throw new InvalidReportException("A removed comment cannot be kept from the active queue.");
        }
        post.clearFlags();
    }

    public void reviewFlaggedComment(Comment comment) {
        requirePermission("review_flagged_post");
        Comment post = Objects.requireNonNull(comment, "Comment must not be null.");
        requireFlagged(post.getFlagCount());
    }

    public Authority createAuthorityAccount(
            String userId,
            String username,
            String passwordHash,
            String agency,
            String jurisdiction) {
        requirePermission("create_authority_account");
        return new Authority(userId, username, passwordHash, agency, jurisdiction);
    }

    private static void requireFlagged(int flagCount) {
        if (flagCount < 1) {
            throw new InvalidReportException("Only flagged posts can be moderated.");
        }
    }
}

package com.airrs.service;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.Comment;
import com.airrs.model.FlaggedPostView;
import com.airrs.model.ModeratedContentType;
import com.airrs.model.ModerationAction;
import com.airrs.model.ModerationDecision;
import com.airrs.model.Report;
import com.airrs.model.User;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.CommentRepository;
import com.airrs.repository.ModerationRepository;
import com.airrs.repository.ReportRepository;
import com.airrs.repository.UserRepository;

/**
 * Limits admin operations to flagged content, an audit trail, and authority account management.
 */
@Service
public class AdminService {

    private static final String UNKNOWN_PLACE = "Related report unavailable";

    private final ReportRepository reportRepository;
    private final CommentRepository commentRepository;
    private final UserRepository userRepository;
    private final ModerationRepository moderationRepository;
    private final AuthService authService;
    private final PrivacyFilter privacyFilter;

    public AdminService(
            ReportRepository reportRepository,
            CommentRepository commentRepository,
            UserRepository userRepository,
            ModerationRepository moderationRepository,
            AuthService authService,
            PrivacyFilter privacyFilter) {
        this.reportRepository = Objects.requireNonNull(reportRepository, "Report repository must not be null.");
        this.commentRepository = Objects.requireNonNull(commentRepository, "Comment repository must not be null.");
        this.userRepository = Objects.requireNonNull(userRepository, "User repository must not be null.");
        this.moderationRepository = Objects.requireNonNull(
                moderationRepository, "Moderation repository must not be null.");
        this.authService = Objects.requireNonNull(authService, "Auth service must not be null.");
        this.privacyFilter = Objects.requireNonNull(privacyFilter, "Privacy filter must not be null.");
    }

    public List<FlaggedPostView> getFlaggedPosts(User actor) {
        Admin admin = requireAdmin(actor, "review_flagged_post");
        List<FlaggedPostView> flagged = new ArrayList<>();
        for (Report report : reportRepository.findAll()) {
            if (report.getFlagCount() > 0 && !report.isRemoved()) {
                var publicView = admin.reviewFlaggedPost(report);
                flagged.add(new FlaggedPostView(
                        report.getReportId(),
                        ModeratedContentType.REPORT,
                        publicView.category(),
                        publicView.description(),
                        publicView.place(),
                        publicView.createdAt(),
                        publicView.flagCount()));
            }
        }
        for (Comment comment : commentRepository.findFlagged()) {
            admin.reviewFlaggedComment(comment);
            var parentReport = reportRepository.findById(comment.getReportId());
            String place = parentReport.map(Report::getPlace).orElse(UNKNOWN_PLACE);
            LocalDateTime createdAt = parentReport.map(Report::getCreatedAt).orElse(LocalDateTime.MIN);
            flagged.add(new FlaggedPostView(
                    comment.getCommentId(),
                    ModeratedContentType.COMMENT,
                    "COMMENT",
                    comment.getText(),
                    place,
                    createdAt,
                    comment.getFlagCount()));
        }
        return flagged.stream()
                .sorted(Comparator.comparingInt(FlaggedPostView::flagCount).reversed()
                        .thenComparing(FlaggedPostView::createdAt, Comparator.reverseOrder()))
                .toList();
    }

    public List<ModerationDecision> getAuditTrail(User actor) {
        requireAdmin(actor, "review_flagged_post");
        return moderationRepository.findAll();
    }

    public void keepReport(User actor, String reportId) {
        Admin admin = requireAdmin(actor, "keep_post");
        Report report = findReport(reportId);
        admin.keepPost(report);
        reportRepository.save(report);
        recordDecision(admin, reportId, ModeratedContentType.REPORT, ModerationAction.KEPT,
                "Kept after moderation review.");
    }

    public void removeReport(User actor, String reportId, String reason) {
        Admin admin = requireAdmin(actor, "remove_post");
        String sanitizedReason = validateRemovalReason(reason);
        Report report = findReport(reportId);
        admin.removePost(report);
        reportRepository.save(report);
        recordDecision(admin, reportId, ModeratedContentType.REPORT, ModerationAction.REMOVED, sanitizedReason);
    }

    public void keepComment(User actor, String commentId) {
        Admin admin = requireAdmin(actor, "keep_post");
        Comment comment = findComment(commentId);
        admin.keepPost(comment);
        commentRepository.save(comment);
        recordDecision(admin, commentId, ModeratedContentType.COMMENT, ModerationAction.KEPT,
                "Kept after moderation review.");
    }

    public void removeComment(User actor, String commentId, String reason) {
        Admin admin = requireAdmin(actor, "remove_post");
        String sanitizedReason = validateRemovalReason(reason);
        Comment comment = findComment(commentId);
        admin.removePost(comment);
        commentRepository.save(comment);
        recordDecision(admin, commentId, ModeratedContentType.COMMENT, ModerationAction.REMOVED, sanitizedReason);
    }

    public List<Authority> getAuthorities(User actor) {
        requireAdmin(actor, "manage_authority_account");
        return userRepository.findAll().stream()
                .filter(Authority.class::isInstance)
                .map(Authority.class::cast)
                .sorted(Comparator.comparing(Authority::getUsername, String.CASE_INSENSITIVE_ORDER))
                .toList();
    }

    public Authority createAuthority(
            User actor,
            String username,
            String temporaryPassword,
            String agency,
            String jurisdiction) {
        Admin admin = requireAdmin(actor, "create_authority_account");
        if (username == null || username.isBlank()
                || temporaryPassword == null || temporaryPassword.isBlank()
                || agency == null || agency.isBlank()
                || jurisdiction == null || jurisdiction.isBlank()) {
            throw new IllegalArgumentException("Username, temporary password, agency, and jurisdiction are required.");
        }
        if (temporaryPassword.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new IllegalArgumentException("Temporary password must not exceed 72 UTF-8 bytes.");
        }
        if (userRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("That username is already in use.");
        }
        return authService.createAuthorityAccount(
                admin,
                UUID.randomUUID().toString(),
                username.trim(),
                temporaryPassword,
                agency.trim(),
                jurisdiction.trim());
    }

    public void setAuthorityEnabled(User actor, String authorityId, boolean enabled) {
        requireAdmin(actor, "manage_authority_account");
        User user = userRepository.findById(authorityId)
                .orElseThrow(() -> new ReportNotFoundException("authority account"));
        if (!(user instanceof Authority authority)) {
            throw new ReportNotFoundException("authority account");
        }
        authority.setEnabled(enabled);
        userRepository.save(authority, null);
    }

    private void recordDecision(
            Admin admin,
            String targetId,
            ModeratedContentType targetType,
            ModerationAction action,
            String reason) {
        moderationRepository.save(new ModerationDecision(
                UUID.randomUUID().toString(),
                targetId,
                targetType,
                action,
                reason,
                admin.getUserId(),
                LocalDateTime.now()));
    }

    private Report findReport(String reportId) {
        return reportRepository.findById(reportId)
                .orElseThrow(() -> new ReportNotFoundException("report"));
    }

    private Comment findComment(String commentId) {
        return commentRepository.findById(commentId)
                .orElseThrow(() -> new ReportNotFoundException("comment"));
    }

    private String validateRemovalReason(String reason) {
        if (reason == null || reason.isBlank() || reason.trim().length() > 300) {
            throw new InvalidReportException("Give a removal reason between 1 and 300 characters.");
        }
        return privacyFilter.sanitize(reason.trim());
    }

    private static Admin requireAdmin(User actor, String action) {
        if (!(actor instanceof Admin admin) || !admin.hasPermission(action)) {
            throw new UnauthorizedAccessException("An authenticated admin is required to " + action + ".");
        }
        return admin;
    }
}

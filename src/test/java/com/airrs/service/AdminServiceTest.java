package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCrypt;

import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.Comment;
import com.airrs.model.FlaggedPostView;
import com.airrs.model.ModerationAction;
import com.airrs.model.Role;
import com.airrs.model.Status;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.repository.AirrsDataStore;
import com.airrs.repository.AlertRepository;
import com.airrs.repository.CommentRepository;
import com.airrs.repository.ModerationRepository;
import com.airrs.repository.ReportRepository;
import com.airrs.repository.UserRepository;

/**
 * Verifies flagged-only moderation, durable decisions, removal tracking, and account lifecycle rules.
 */
class AdminServiceTest {

    @TempDir
    Path tempDir;

    private AirrsDataStore dataStore;
    private ReportRepository reportRepository;
    private CommentRepository commentRepository;
    private ModerationRepository moderationRepository;
    private UserRepository userRepository;
    private ReportService reportService;
    private AdminService adminService;
    private Admin admin;
    private Authority authority;

    @BeforeEach
    void setUp() {
        dataStore = new AirrsDataStore(tempDir.resolve("admin-data.json"));
        reportRepository = new ReportRepository(dataStore);
        commentRepository = new CommentRepository(dataStore);
        moderationRepository = new ModerationRepository(dataStore);
        userRepository = new UserRepository(dataStore);
        PatternAnalyzer patternAnalyzer = new PatternAnalyzer(reportRepository);
        reportService = new ReportService(
                reportRepository,
                new RuleBasedClassifier(reportRepository, patternAnalyzer),
                patternAnalyzer,
                new PrivacyFilter(),
                new AlertRepository(dataStore),
                new TemplateSummarizer());
        AuthService authService = new AuthService(userRepository);
        adminService = new AdminService(
                reportRepository,
                commentRepository,
                userRepository,
                moderationRepository,
                authService,
                new PrivacyFilter());
        String adminHash = BCrypt.hashpw("admin-password", BCrypt.gensalt());
        admin = (Admin) userRepository.save(
                new Admin("admin-1", "admin", adminHash), adminHash);
        admin.login("admin-password");
        authority = new Authority(
                "authority-1",
                "responder",
                BCrypt.hashpw("authority-password", BCrypt.gensalt()),
                "Campus Security",
                "Campus Security");
        authority.login("authority-password");
    }

    @Test
    void queueContainsOnlyFlaggedReportsAndCommentsAndKeepActionsClearCountsAndAudit() {
        String unflaggedCode = submitReport("A person was seen near the campus library after class.");
        String flaggedCode = submitReport("A person followed me near the campus library after class.");
        var flaggedReport = reportRepository.findByCode(flaggedCode);
        flaggedReport.flag("reader-session-1");
        flaggedReport.flag("reader-session-2");
        reportRepository.save(flaggedReport);

        Comment flaggedComment = new Comment("comment-1", flaggedReport.getReportId(), "Please review this post.");
        flaggedComment.flag();
        commentRepository.save(flaggedComment);
        Comment removedComment = new Comment("comment-3", flaggedReport.getReportId(), "This comment is false.");
        removedComment.flag();
        commentRepository.save(removedComment);
        commentRepository.save(new Comment("comment-2", flaggedReport.getReportId(), "This comment is not flagged."));

        List<FlaggedPostView> queue = adminService.getFlaggedPosts(admin);
        assertEquals(3, queue.size());
        assertTrue(queue.stream().anyMatch(post -> post.targetId().equals(flaggedReport.getReportId())));
        assertTrue(queue.stream().anyMatch(post -> post.targetId().equals("comment-1")));
        assertFalse(reportRepository.findByCode(unflaggedCode).isRemoved());

        adminService.keepReport(admin, flaggedReport.getReportId());
        adminService.keepComment(admin, flaggedComment.getCommentId());
        adminService.removeComment(admin, removedComment.getCommentId(), "Confirmed as false content.");

        assertEquals(0, reportRepository.findById(flaggedReport.getReportId()).orElseThrow().getFlagCount());
        assertEquals(0, commentRepository.findById("comment-1").orElseThrow().getFlagCount());
        assertTrue(commentRepository.findById("comment-3").orElseThrow().isRemoved());
        assertEquals(3, adminService.getAuditTrail(admin).size());
        assertEquals(2, adminService.getAuditTrail(admin).stream()
                .filter(decision -> decision.action() == ModerationAction.KEPT).count());
        assertTrue(adminService.getAuditTrail(admin).stream()
                .anyMatch(decision -> decision.action() == ModerationAction.REMOVED));
    }

    @Test
    void removingAFlaggedReportHidesItAndTrackingShowsDismissalWithoutChangingInternalStatus() {
        String trackingCode = submitReport("A person followed me near the campus library after class.");
        var report = reportRepository.findByCode(trackingCode);
        report.flag("reader-session");
        reportRepository.save(report);

        adminService.removeReport(admin, report.getReportId(), "Review confirmed this post was false.");

        var tracked = reportService.getReportForTracking(trackingCode);
        assertEquals(Status.DISMISSED, tracked.status());
        assertEquals("Removed after moderation", tracked.publicNotes().get(0).text());
        assertTrue(tracked.removed());
        assertTrue(reportService.getFeed(null, null, null).isEmpty());
        assertEquals(Status.RECEIVED, reportRepository.findById(report.getReportId()).orElseThrow().getStatus());
        assertEquals(ModerationAction.REMOVED, adminService.getAuditTrail(admin).get(0).action());
        assertEquals("Review confirmed this post was false.", adminService.getAuditTrail(admin).get(0).reason());
        ReportRepository reloadedReports = new ReportRepository(
                new AirrsDataStore(tempDir.resolve("admin-data.json")));
        assertEquals(Status.DISMISSED, reloadedReports.findByCode(trackingCode).getPublicView().status());
        assertEquals(1, new ModerationRepository(
                new AirrsDataStore(tempDir.resolve("admin-data.json"))).findAll().size());
    }

    @Test
    void authorityAccountsAreHashedUniqueAndCanBeDisabledAndEnabled() throws IOException {
        Authority created = adminService.createAuthority(
                admin,
                "new-responder",
                "temporary-password",
                "Campus Security",
                "Campus Security");

        assertEquals(Role.AUTHORITY, created.getRole());
        assertTrue(new AuthService(userRepository).login("new-responder", "temporary-password").isPresent());
        assertThrows(IllegalArgumentException.class, () -> adminService.createAuthority(
                admin,
                "NEW-RESPONDER",
                "another-password",
                "Campus Security",
                "Campus Security"));

        adminService.setAuthorityEnabled(admin, created.getUserId(), false);
        assertFalse(new AuthService(userRepository).login("new-responder", "temporary-password").isPresent());
        adminService.setAuthorityEnabled(admin, created.getUserId(), true);
        assertTrue(new AuthService(userRepository).login("new-responder", "temporary-password").isPresent());
        assertTrue(userRepository.findById(created.getUserId()).orElseThrow().isEnabled());
        assertFalse(Files.readString(tempDir.resolve("admin-data.json")).contains("temporary-password"));
    }

    @Test
    void authorityCannotBrowseOrUseAdminModerationAndAccountActions() {
        String trackingCode = submitReport("A person followed me near the campus library after class.");
        var report = reportRepository.findByCode(trackingCode);

        assertThrows(UnauthorizedAccessException.class, () -> adminService.getFlaggedPosts(authority));
        assertThrows(UnauthorizedAccessException.class, () -> adminService.keepReport(authority, report.getReportId()));
        assertThrows(UnauthorizedAccessException.class,
                () -> adminService.removeReport(authority, report.getReportId(), "False post"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adminService.createAuthority(
                        authority, "someone", "temporary", "Agency", "Campus"));
        assertThrows(UnauthorizedAccessException.class,
                () -> adminService.setAuthorityEnabled(authority, "authority-1", false));
    }

    private String submitReport(String description) {
        return reportService.submitReport(
                description,
                "Campus Library",
                com.airrs.model.IncidentCategory.HARASSMENT,
                null);
    }
}

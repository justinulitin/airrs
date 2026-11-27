package com.airrs.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.security.crypto.bcrypt.BCrypt;

import com.airrs.model.Admin;
import com.airrs.model.Comment;
import com.airrs.model.IncidentCategory;
import com.airrs.model.IncidentReport;
import com.airrs.model.Report;
import com.airrs.model.User;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.service.AuthService;
import com.airrs.util.HashUtil;

/**
 * Ensures all repositories share and restore the same JSON-backed in-memory data.
 */
class RepositoryPersistenceTest {

    @TempDir
    Path tempDir;

    @Test
    void persistsReportsUsersAndCommentsWithoutRawTrackingCodes() throws Exception {
        Path dataFile = tempDir.resolve("airrs-data.json");
        AirrsDataStore store = new AirrsDataStore(dataFile);
        ReportRepository reports = new ReportRepository(store);
        UserRepository users = new UserRepository(store);
        CommentRepository comments = new CommentRepository(store);

        String trackingCode = "JD-7K3Q-9XPM";
        IncidentReport report = new IncidentReport(
                "report-1",
                HashUtil.sha256(trackingCode),
                "Someone followed me beside the student center.",
                "Student Center",
                LocalDateTime.now(),
                IncidentCategory.STALKING,
                "Authority-only notes");
        report.addCorroboration("session-token");
        reports.save(report);

        String adminHash = BCrypt.hashpw("admin-password", BCrypt.gensalt());
        Admin admin = new Admin("admin-1", "admin", adminHash);
        admin.login("admin-password");
        new AuthService(users).createAuthorityAccount(
                admin,
                "authority-1",
                "responder",
                "safe-password",
                "Campus Security",
                "Main Campus");
        Comment comment = new Comment("comment-1", "report-1", "Thank you for sharing.");
        comment.flag();
        comments.save(comment);

        String json = Files.readString(dataFile);
        assertFalse(json.contains(trackingCode));
        assertFalse(json.contains("safe-password"));
        assertFalse(json.contains("session-token"));

        AirrsDataStore reloadedStore = new AirrsDataStore(dataFile);
        ReportRepository reloadedReports = new ReportRepository(reloadedStore);
        UserRepository reloadedUsers = new UserRepository(reloadedStore);
        CommentRepository reloadedComments = new CommentRepository(reloadedStore);

        assertEquals(1, reloadedReports.findAll().size());
        Report restored = reloadedReports.findByCode(trackingCode);
        assertEquals(1, restored.getCorroborations());
        assertThrows(InvalidReportException.class, () -> restored.addCorroboration("session-token"));
        assertEquals(1, reloadedComments.findById("comment-1").orElseThrow().getFlagCount());
        User loggedIn = new AuthService(reloadedUsers).login("responder", "safe-password").orElseThrow();
        assertTrue(loggedIn.isLoggedIn());
    }
}

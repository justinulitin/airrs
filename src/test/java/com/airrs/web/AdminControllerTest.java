package com.airrs.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.bcrypt.BCrypt;
import org.springframework.test.web.servlet.MockMvc;

import com.airrs.config.StaffSession;
import com.airrs.config.WebConfig;
import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.FlaggedPostView;
import com.airrs.model.ModeratedContentType;
import com.airrs.model.ModerationAction;
import com.airrs.model.ModerationDecision;
import com.airrs.repository.UserRepository;
import com.airrs.service.AdminService;

/**
 * Verifies admin page rendering and form wiring for moderation and Authority account management.
 */
@WebMvcTest(AdminController.class)
@Import({WebConfig.class, StaffAccessExceptionHandler.class})
class AdminControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AdminService adminService;

    @MockBean
    private UserRepository userRepository;

    private Admin admin;
    private MockHttpSession session;

    @BeforeEach
    void setUp() {
        admin = new Admin(
                "admin-1",
                "moderator",
                BCrypt.hashpw("admin-password", BCrypt.gensalt()));
        admin.login("admin-password");
        when(userRepository.findById("admin-1")).thenReturn(Optional.of(admin));
        session = new MockHttpSession();
        session.setAttribute(StaffSession.USER_ID, "admin-1");
        session.setAttribute(StaffSession.ROLE, "ADMIN");
    }

    @Test
    void flaggedPageRendersOnlyServiceProvidedFlaggedItemsAndAudit() throws Exception {
        when(adminService.getFlaggedPosts(admin)).thenReturn(List.of(
                new FlaggedPostView(
                        "report-1",
                        ModeratedContentType.REPORT,
                        "STALKING",
                        "A person followed me near the campus library after class.",
                        "Campus Library",
                        LocalDateTime.of(2026, 11, 25, 10, 0),
                        2)));
        when(adminService.getAuditTrail(admin)).thenReturn(List.of(new ModerationDecision(
                "decision-1",
                "old-report",
                ModeratedContentType.REPORT,
                ModerationAction.REMOVED,
                "Confirmed false content.",
                "admin-1",
                LocalDateTime.of(2026, 11, 24, 10, 0))));

        mockMvc.perform(get("/admin/flagged").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("A person followed me")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("2")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Remove (proven false)")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Confirmed false content.")));
    }

    @Test
    void removeRequiresReasonAndValidRemovalCallsTheModerationService() throws Exception {
        when(adminService.getFlaggedPosts(admin)).thenReturn(List.of());
        when(adminService.getAuditTrail(admin)).thenReturn(List.of());

        mockMvc.perform(post("/admin/reports/report-1/remove")
                        .session(session)
                        .param("reason", "Confirmed false content."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/flagged"));

        verify(adminService).removeReport(admin, "report-1", "Confirmed false content.");
    }

    @Test
    void authorityAccountsCanBeCreatedWithTemporaryCredentials() throws Exception {
        Authority authority = new Authority(
                "authority-1",
                "campus-responder",
                BCrypt.hashpw("temporary-password", BCrypt.gensalt()),
                "Campus Security",
                "Campus Security");
        when(adminService.getAuthorities(admin)).thenReturn(List.of(authority));
        when(adminService.createAuthority(any(), any(), any(), any(), any())).thenReturn(authority);

        mockMvc.perform(get("/admin/accounts").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("campus-responder")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Create Authority account")));

        mockMvc.perform(post("/admin/accounts")
                        .session(session)
                        .param("username", "campus-responder")
                        .param("temporaryPassword", "temporary-password")
                        .param("agency", "Campus Security")
                        .param("jurisdiction", "Campus Security"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/admin/accounts"));

        verify(adminService).createAuthority(
                admin,
                "campus-responder",
                "temporary-password",
                "Campus Security",
                "Campus Security");
    }

    @Test
    void authorityRoleGetsFriendly403PageWhenOpeningAdminRoutes() throws Exception {
        Authority authority = new Authority(
                "authority-1",
                "campus-responder",
                BCrypt.hashpw("authority-password", BCrypt.gensalt()),
                "Campus Security",
                "Campus Security");
        authority.login("authority-password");
        when(userRepository.findById("authority-1")).thenReturn(Optional.of(authority));
        MockHttpSession authoritySession = new MockHttpSession();
        authoritySession.setAttribute(StaffSession.USER_ID, "authority-1");
        authoritySession.setAttribute(StaffSession.ROLE, "AUTHORITY");

        mockMvc.perform(get("/admin/flagged").session(authoritySession))
                .andExpect(status().isForbidden())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Access denied")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("tel:911")));
    }
}

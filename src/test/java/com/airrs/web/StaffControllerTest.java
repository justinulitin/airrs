package com.airrs.web;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.LocalDateTime;
import java.util.Collections;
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
import org.springframework.test.web.servlet.MvcResult;

import com.airrs.config.StaffSession;
import com.airrs.config.WebConfig;
import com.airrs.model.Authority;
import com.airrs.model.AuthorityReportView;
import com.airrs.model.IncidentCategory;
import com.airrs.model.PublicNote;
import com.airrs.model.RecurrenceAlert;
import com.airrs.model.ReportType;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.repository.UserRepository;
import com.airrs.service.AuthService;
import com.airrs.service.AuthorityService;
import com.airrs.service.HotspotMatrix;

/**
 * Checks staff login session contents, role enforcement, and logout without real credentials storage.
 */
@WebMvcTest(StaffController.class)
@Import({WebConfig.class, StaffAccessExceptionHandler.class})
class StaffControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AuthService authService;

    @MockBean
    private AuthorityService authorityService;

    @MockBean
    private UserRepository userRepository;

    private Authority authority;

    @BeforeEach
    void setUp() {
        authority = new Authority(
                "authority-1",
                "responder",
                BCrypt.hashpw("authority-password", BCrypt.gensalt()),
                "Campus Security",
                "Campus Security");
        authority.login("authority-password");
    }

    @Test
    void successfulLoginStoresOnlyStaffIdAndRoleInTheSession() throws Exception {
        when(authService.login("responder", "authority-password")).thenReturn(Optional.of(authority));

        MvcResult result = mockMvc.perform(post("/login")
                        .param("username", "responder")
                        .param("password", "authority-password"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/authority/dashboard"))
                .andReturn();

        MockHttpSession session = (MockHttpSession) result.getRequest().getSession(false);
        assertEquals("authority-1", session.getAttribute(StaffSession.USER_ID));
        assertEquals("AUTHORITY", session.getAttribute(StaffSession.ROLE));
        assertEquals(2, Collections.list(session.getAttributeNames()).size());
        assertNull(session.getAttribute("password"));
    }

    @Test
    void invalidCredentialsShowOneGenericMessage() throws Exception {
        when(authService.login(anyString(), anyString())).thenReturn(Optional.empty());

        mockMvc.perform(post("/login")
                        .param("username", "unknown")
                        .param("password", "incorrect"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Invalid username or password.")));
    }

    @Test
    void authorityCanOpenDashboardButCannotOpenAdminPages() throws Exception {
        when(userRepository.findById("authority-1")).thenReturn(Optional.of(authority));
        when(authorityService.getReports(any(), any(), any(), any())).thenReturn(List.of(sampleReport()));
        when(authorityService.getAlerts(any())).thenReturn(List.of(new RecurrenceAlert(
                "alert-1",
                "Campus Gate",
                IncidentCategory.STALKING,
                3,
                LocalDateTime.of(2026, 11, 20, 10, 0),
                LocalDateTime.of(2026, 11, 25, 10, 0),
                "3 STALKING reports at Campus Gate between November 20 and November 25. Highest level: MEDIUM.",
                LocalDateTime.of(2026, 11, 25, 10, 0),
                false)));
        when(authorityService.getPlaces(any())).thenReturn(List.of("Campus Gate"));
        when(authorityService.getHotspotMatrix(any()))
                .thenReturn(new HotspotMatrix(
                        new String[]{"Campus Gate"}, new String[]{"STALKING"}, new int[][]{{2}}));
        MockHttpSession session = staffSession();

        mockMvc.perform(get("/authority/dashboard").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Routed reports")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Campus Gate")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("STALKING")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("View this area in hotspots")));

        mockMvc.perform(get("/admin/accounts").session(session))
                .andExpect(status().isForbidden())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Access denied")));
    }

    @Test
    void authorityReportDetailsRenderAndValidatedActionsRedirectAfterSaving() throws Exception {
        when(userRepository.findById("authority-1")).thenReturn(Optional.of(authority));
        when(authorityService.getReport(authority, "report-1")).thenReturn(sampleReport());
        MockHttpSession session = staffSession();

        mockMvc.perform(get("/authority/reports/report-1").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Authority-only case details")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Update this report")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("The review has started.")));

        mockMvc.perform(post("/authority/reports/report-1/status")
                        .session(session)
                        .param("status", "UNDER_REVIEW"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/authority/reports/report-1"));

        verify(authorityService).updateStatus(authority, "report-1", Status.UNDER_REVIEW);
    }

    @Test
    void invalidAuthorityActionRendersFriendlyValidationErrors() throws Exception {
        when(userRepository.findById("authority-1")).thenReturn(Optional.of(authority));
        when(authorityService.getReport(authority, "report-1")).thenReturn(sampleReport());

        mockMvc.perform(post("/authority/reports/report-1/threat-level")
                        .session(staffSession())
                        .param("threatLevel", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Give a reason for changing the threat level.")));
    }

    @Test
    void logoutClearsTheStaffLoginStateAndReturnsHome() throws Exception {
        MockHttpSession session = staffSession();

        mockMvc.perform(post("/logout").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));

        verify(authService).logoutById("authority-1");
    }

    private MockHttpSession staffSession() {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(StaffSession.USER_ID, "authority-1");
        session.setAttribute(StaffSession.ROLE, "AUTHORITY");
        return session;
    }

    private static AuthorityReportView sampleReport() {
        return new AuthorityReportView(
                "report-1",
                ReportType.INCIDENT,
                "STALKING",
                "A person followed me near the campus library after class.",
                "Campus Gate",
                LocalDateTime.of(2026, 11, 25, 10, 0),
                Status.RECEIVED,
                ThreatLevel.MEDIUM,
                List.of("Repeated following was reported."),
                List.of(new PublicNote(
                        "The review has started.", LocalDateTime.of(2026, 11, 25, 11, 0))),
                2,
                1,
                3,
                "Authority-only case details");
    }
}

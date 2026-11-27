package com.airrs.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

import java.time.LocalDateTime;
import java.util.List;

import jakarta.servlet.http.HttpSession;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.airrs.model.PublicNote;
import com.airrs.model.PublicReportView;
import com.airrs.model.ReportType;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.repository.UserRepository;
import com.airrs.service.ReportService;
import com.airrs.service.TrackingRateLimiter;

/**
 * Verifies tracking lookup behavior and that only public report data reaches its result page.
 */
@WebMvcTest(PageController.class)
class TrackingFlowControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ReportService reportService;

    @MockBean
    private TrackingRateLimiter trackingRateLimiter;

    @MockBean
    private UserRepository userRepository;

    @BeforeEach
    void setUp() {
        when(trackingRateLimiter.tryAcquire(any(HttpSession.class))).thenReturn(true);
    }

    @Test
    void trackFormNormalizesTheSubmittedCodeAndShowsPublicStatusNotesAndHotlines() throws Exception {
        String trackingCode = "JD-7K3Q-9XPM";
        PublicReportView report = new PublicReportView(
                "report-1",
                ReportType.INCIDENT,
                "STALKING",
                "A person followed me near the library.",
                "Campus Library",
                LocalDateTime.now().minusDays(1),
                Status.UNDER_REVIEW,
                ThreatLevel.MEDIUM,
                List.of("- Repeated following: +2."),
                List.of(new PublicNote("The authority has started a review.", LocalDateTime.of(2026, 11, 25, 10, 30))),
                0,
                0,
                false);
        when(reportService.getReportForTracking(trackingCode)).thenReturn(report);

        MvcResult postResult = mockMvc.perform(post("/track").param("trackingCode", "  jd-7k3q-9xpm  "))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/track/result"))
                .andExpect(flash().attribute("trackedReport", report))
                .andReturn();

        MockHttpSession session = (MockHttpSession) postResult.getRequest().getSession(false);
        mockMvc.perform(get("/track/result").session(session))
                .andExpect(status().isOk())
                .andExpect(view().name("track-result"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Under review")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("The authority has started a review.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("2026-11-25 10:30")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("tel:911")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Why this level?")));

        verify(reportService).getReportForTracking(trackingCode);
    }

    @Test
    void unknownCodesShowOneGenericNotFoundMessage() throws Exception {
        when(reportService.getReportForTracking("JD-XXXX-XXXX"))
                .thenThrow(new ReportNotFoundException("tracking code"));

        mockMvc.perform(post("/track").param("trackingCode", " jd-xxxx-xxxx "))
                .andExpect(status().isOk())
                .andExpect(view().name("track"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("We couldn&#39;t find that code")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("similar"))));
    }

    @Test
    void rateLimitedTrackingAttemptsDoNotQueryReports() throws Exception {
        when(trackingRateLimiter.tryAcquire(any(HttpSession.class))).thenReturn(false);

        mockMvc.perform(post("/track").param("trackingCode", "JD-7K3Q-9XPM"))
                .andExpect(status().isOk())
                .andExpect(view().name("track"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Too many attempts. Please wait before trying again.")));

        verify(reportService, never()).getReportForTracking(any());
    }

    @Test
    void dismissedReportsUseASeparateEndState() throws Exception {
        when(reportService.getReportForTracking("JD-7K3Q-9XPM"))
                .thenReturn(new PublicReportView(
                        "report-1",
                        ReportType.INCIDENT,
                        "OTHER",
                        "A concern was reported near the campus library after class.",
                        "Campus Library",
                        LocalDateTime.now(),
                        Status.DISMISSED,
                        ThreatLevel.LOW,
                        List.of("The report was reviewed."),
                        List.of(),
                        0,
                        0,
                        false));
        MvcResult postResult = mockMvc.perform(post("/track").param("trackingCode", "JD-7K3Q-9XPM"))
                .andExpect(status().is3xxRedirection())
                .andReturn();

        mockMvc.perform(get("/track/result").session(
                        (MockHttpSession) postResult.getRequest().getSession(false)))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Report dismissed")))
                .andExpect(content().string(org.hamcrest.Matchers.not(
                        org.hamcrest.Matchers.containsString("status-stepper"))));
    }
}

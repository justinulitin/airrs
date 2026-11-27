package com.airrs.web;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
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
import org.mockito.ArgumentCaptor;

import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.PublicReportView;
import com.airrs.model.ReportType;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.repository.UserRepository;
import com.airrs.service.ReportService;
import com.airrs.service.TrackingRateLimiter;

/**
 * Verifies the reporter's web flow without writing test submissions to the real JSON store.
 */
@WebMvcTest(PageController.class)
class ReporterFlowControllerTest {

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
        when(reportService.getFeed(any(), any(), any())).thenReturn(List.of());
        when(trackingRateLimiter.tryAcquire(any(HttpSession.class))).thenReturn(true);
    }

    @Test
    void reportFormOffersBothReportTypesAndPlaceCatalog() throws Exception {
        mockMvc.perform(get("/report"))
                .andExpect(status().isOk())
                .andExpect(view().name("report-form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Campus Gate")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("UNLIT_PATH")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Your report is anonymous.")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("masked before publication.")));
    }

    @Test
    void homeShowsFilteredFeedCardsWithThreatExplanationAndActions() throws Exception {
        when(reportService.getFeed("STALKING", "Campus Library", ThreatLevel.HIGH))
                .thenReturn(List.of(new PublicReportView(
                        "report-1",
                        ReportType.INCIDENT,
                        "STALKING",
                        "A person followed me near the campus library after class.",
                        "Campus Library",
                        LocalDateTime.now().minusHours(2),
                        Status.RECEIVED,
                        ThreatLevel.HIGH,
                        List.of("- Repeated following: +2."),
                        List.of(),
                        3,
                        0,
                        false)));

        mockMvc.perform(get("/")
                        .param("category", "STALKING")
                        .param("place", "Campus Library")
                        .param("level", "HIGH"))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString("A person followed me")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("High")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Why this level?")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Heard")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Flag")));

        verify(reportService).getFeed("STALKING", "Campus Library", ThreatLevel.HIGH);
    }

    @Test
    void invalidDescriptionIsShownWithItsOriginalInput() throws Exception {
        mockMvc.perform(post("/report")
                        .param("reportType", "INCIDENT")
                        .param("category", "HARASSMENT")
                        .param("place", "Campus Gate")
                        .param("description", "Too short"))
                .andExpect(status().isOk())
                .andExpect(view().name("report-form"))
                .andExpect(content().string(org.hamcrest.Matchers.containsString("Too short")))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "Report description must contain 20 to 1000 characters.")));
    }

    @Test
    void validIncidentShowsCodeOnceThenRedirectsAfterRefresh() throws Exception {
        String trackingCode = "JD-7K3Q-9XPM";
        when(reportService.submitReport(
                "I was followed near the campus library after class.",
                "Campus Library",
                IncidentCategory.STALKING,
                null)).thenReturn(trackingCode);

        MvcResult postResult = mockMvc.perform(post("/report")
                        .param("reportType", "INCIDENT")
                        .param("category", "STALKING")
                        .param("place", "Campus Library")
                        .param("description", "I was followed near the campus library after class."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/report/success"))
                .andExpect(flash().attribute("trackingCode", trackingCode))
                .andReturn();

        MockHttpSession session = (MockHttpSession) postResult.getRequest().getSession(false);
        mockMvc.perform(get("/report/success").session(session))
                .andExpect(status().isOk())
                .andExpect(content().string(org.hamcrest.Matchers.containsString(trackingCode)))
                .andExpect(content().string(org.hamcrest.Matchers.containsString(
                        "We cannot recover this code.")));

        mockMvc.perform(get("/report/success").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void successPageCannotBeOpenedWithoutTheOneTimeFlashCode() throws Exception {
        mockMvc.perform(get("/report/success"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/"));
    }

    @Test
    void validHazardSubmitsUsingHazardType() throws Exception {
        when(reportService.submitReport(
                "The lights along this walkway have been broken for several nights.",
                "East Walkway",
                HazardType.UNLIT_PATH)).thenReturn("JD-2ABC-3DEF");

        mockMvc.perform(post("/report")
                        .param("reportType", "HAZARD")
                        .param("hazardType", "UNLIT_PATH")
                        .param("place", "East Walkway")
                        .param("description", "The lights along this walkway have been broken for several nights."))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/report/success"))
                .andExpect(flash().attribute("trackingCode", "JD-2ABC-3DEF"));

        verify(reportService).submitReport(
                "The lights along this walkway have been broken for several nights.",
                "East Walkway",
                HazardType.UNLIT_PATH);
    }

    @Test
    void heardIsLimitedToOneAnonymousSessionPerReport() throws Exception {
        doNothing().doThrow(new InvalidReportException(
                        "This anonymous session has already corroborated this report."))
                .when(reportService).corroborateById(eq("report-1"), anyString());

        MvcResult first = mockMvc.perform(post("/reports/report-1/heard"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) first.getRequest().getSession(false);

        mockMvc.perform(post("/reports/report-1/heard").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("feedbackMessage",
                        "This anonymous session has already corroborated this report."));

        ArgumentCaptor<String> sessionTokens = ArgumentCaptor.forClass(String.class);
        verify(reportService, times(2)).corroborateById(eq("report-1"), sessionTokens.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                sessionTokens.getAllValues().get(0), sessionTokens.getAllValues().get(1));
    }

    @Test
    void flagIsLimitedToOneAnonymousSessionPerReport() throws Exception {
        doNothing().doThrow(new InvalidReportException(
                        "This anonymous session has already flagged this report."))
                .when(reportService).flagById(eq("report-1"), anyString());

        MvcResult first = mockMvc.perform(post("/reports/report-1/flag"))
                .andExpect(status().is3xxRedirection())
                .andReturn();
        MockHttpSession session = (MockHttpSession) first.getRequest().getSession(false);

        mockMvc.perform(post("/reports/report-1/flag").session(session))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attribute("feedbackMessage",
                        "This anonymous session has already flagged this report."));

        ArgumentCaptor<String> sessionTokens = ArgumentCaptor.forClass(String.class);
        verify(reportService, times(2)).flagById(eq("report-1"), sessionTokens.capture());
        org.junit.jupiter.api.Assertions.assertEquals(
                sessionTokens.getAllValues().get(0), sessionTokens.getAllValues().get(1));
    }
}

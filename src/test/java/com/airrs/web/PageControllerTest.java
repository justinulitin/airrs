package com.airrs.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Confirms every placeholder route renders the shared emergency banner and footer.
 */
@SpringBootTest
@AutoConfigureMockMvc
class PageControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void everyPageWithoutOneTimeFlashStateRendersTheSharedEmergencyContactsAndFooter() throws Exception {
        List<String> routes = List.of(
                "/",
                "/report",
                "/track",
                "/safety-hub",
                "/login",
                "/error-page");

        for (String route : routes) {
            mockMvc.perform(get(route))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString("tel:911")))
                    .andExpect(content().string(containsString(
                            "AIRRS is not an emergency service. In danger, call 911.")));
        }
    }

    @Test
    void homeLinksTheSharedStylesheetAndMobileNavigation() throws Exception {
        mockMvc.perform(get("/"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/css/styles.css")))
                .andExpect(content().string(containsString("Safety Hub")));
    }

    @Test
    void staffPagesRedirectAnonymousVisitorsToLogin() throws Exception {
        for (String route : List.of(
                "/authority/dashboard",
                "/authority/reports/report-1",
                "/admin/flagged",
                "/admin/accounts")) {
            mockMvc.perform(get(route))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(org.springframework.test.web.servlet.result.MockMvcResultMatchers
                            .redirectedUrl("/login"));
        }
    }
}

package com.airrs.web;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Verifies Safety Hub sections are public, render catalog content, and include support options.
 */
@SpringBootTest
@AutoConfigureMockMvc
class SafetyHubControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void allSectionsAreReachableWithoutStaffLoginAndIncludeHotlinesAndHomeLink() throws Exception {
        Map<String, String> sections = Map.of(
                "/safety-hub/tips", "Commuting",
                "/safety-hub/after-an-incident", "Find a place that feels safer",
                "/safety-hub/your-rights", "Summary only, not legal advice.",
                "/safety-hub/myths-and-facts", "Myth: Clothing causes harassment.");

        for (var section : sections.entrySet()) {
            mockMvc.perform(get(section.getKey()))
                    .andExpect(status().isOk())
                    .andExpect(content().string(containsString(section.getValue())))
                    .andExpect(content().string(containsString("tel:911")))
                    .andExpect(content().string(containsString("PNP hotline 177")))
                    .andExpect(content().string(containsString("Aleng Pulis 0919 777 7377")))
                    .andExpect(content().string(containsString("Back to Home")));
        }
    }

    @Test
    void landingPageLinksToAllFourSections() throws Exception {
        mockMvc.perform(get("/safety-hub"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/safety-hub/tips")))
                .andExpect(content().string(containsString("/safety-hub/after-an-incident")))
                .andExpect(content().string(containsString("/safety-hub/your-rights")))
                .andExpect(content().string(containsString("/safety-hub/myths-and-facts")));
    }
}

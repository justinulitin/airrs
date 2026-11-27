package com.airrs.web;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.servlet.RequestDispatcher;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

/**
 * Confirms 404 and 500 pages keep emergency contacts and do not reveal technical details.
 */
@SpringBootTest
@AutoConfigureMockMvc
class FriendlyErrorControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Test
    void notFoundPageShowsRecoveryAndEmergencyContacts() throws Exception {
        mockMvc.perform(get("/error")
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 404))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("Page not found")))
                .andExpect(content().string(containsString("tel:911")))
                .andExpect(content().string(containsString("Return home")));
    }

    @Test
    void serverErrorPageDoesNotExposeStackTraceOrReportContents() throws Exception {
        mockMvc.perform(get("/error")
                        .requestAttr(RequestDispatcher.ERROR_STATUS_CODE, 500))
                .andExpect(status().isInternalServerError())
                .andExpect(content().string(containsString("Something went wrong")))
                .andExpect(content().string(containsString("tel:911")))
                .andExpect(content().string(not(containsString("Exception"))));
    }
}

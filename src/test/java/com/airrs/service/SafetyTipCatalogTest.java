package com.airrs.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Map;
import java.util.stream.Collectors;

import org.junit.jupiter.api.Test;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.airrs.model.SafetyTipSection;

/**
 * Confirms the static Safety Hub resource has the requested complete section content.
 */
class SafetyTipCatalogTest {

    private final SafetyTipCatalog catalog = new SafetyTipCatalog(new ObjectMapper());

    @Test
    void tipsContainThreeEntriesInEachRequestedSubsection() {
        Map<String, Long> counts = catalog.getTipsForSection(SafetyTipSection.TIPS).stream()
                .collect(Collectors.groupingBy(
                        tip -> tip.getSubsection(),
                        Collectors.counting()));

        assertEquals(Map.of(
                "commuting", 3L,
                "campus", 3L,
                "online", 3L,
                "being followed", 3L), counts);
    }

    @Test
    void rightsAndMythsIncludeTheirRequiredDisclaimerSourceAndSixPairs() {
        var rights = catalog.getTipsForSection(SafetyTipSection.YOUR_RIGHTS);
        assertEquals(1, rights.size());
        assertTrue(rights.get(0).getText().contains("Summary only, not legal advice."));
        assertTrue(rights.get(0).getText().contains("Source: Safe Spaces Act (RA 11313)"));

        var mythsAndFacts = catalog.getTipsForSection(SafetyTipSection.MYTHS_FACTS);
        assertEquals(6, mythsAndFacts.size());
        assertTrue(mythsAndFacts.stream().allMatch(tip -> tip.getText().startsWith("Fact:")));
    }
}

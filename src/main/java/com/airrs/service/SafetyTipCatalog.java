package com.airrs.service;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;

import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Service;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.airrs.model.SafetyTip;
import com.airrs.model.SafetyTipSection;

/**
 * Loads the reviewed, static Safety Hub content once so public pages can share the same data.
 */
@Service
public class SafetyTipCatalog {

    private static final String CONTENT_PATH = "data/safety-tips.json";

    private final List<SafetyTip> tips;

    public SafetyTipCatalog(ObjectMapper objectMapper) {
        Objects.requireNonNull(objectMapper, "Object mapper must not be null.");
        try (InputStream input = new ClassPathResource(CONTENT_PATH).getInputStream()) {
            List<SafetyTipData> entries = objectMapper.readValue(input, new TypeReference<>() { });
            if (entries == null || entries.isEmpty()) {
                throw new IllegalStateException("Safety Hub content must not be empty.");
            }
            HashSet<String> ids = new HashSet<>();
            this.tips = entries.stream()
                    .map(SafetyTipCatalog::toSafetyTip)
                    .peek(tip -> {
                        if (!ids.add(tip.getTipId())) {
                            throw new IllegalArgumentException("Duplicate Safety Hub tip ID: " + tip.getTipId());
                        }
                    })
                    .toList();
        } catch (IOException | IllegalArgumentException exception) {
            throw new IllegalStateException("Could not load valid Safety Hub content from " + CONTENT_PATH + ".",
                    exception);
        }
    }

    public List<SafetyTip> getTipsForSection(SafetyTipSection section) {
        Objects.requireNonNull(section, "Safety Hub section must not be null.");
        return tips.stream()
                .filter(tip -> tip.matchesSection(section.name()))
                .toList();
    }

    private static SafetyTip toSafetyTip(SafetyTipData entry) {
        if (entry == null) {
            throw new IllegalArgumentException("Safety Hub content contains an empty entry.");
        }
        return new SafetyTip(entry.tipId(), entry.section(), entry.title(), entry.text(), entry.subsection());
    }

    public record SafetyTipData(
            String tipId,
            SafetyTipSection section,
            String title,
            String text,
            String subsection) {
    }
}

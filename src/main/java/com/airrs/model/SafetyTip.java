package com.airrs.model;

import java.util.Objects;

/**
 * Stores reusable safety guidance so the same tip can be organized across app sections.
 */
public class SafetyTip {

    private final String tipId;
    private final SafetyTipSection section;
    private final String title;
    private final String text;
    private final String subsection;

    public SafetyTip(String tipId, SafetyTipSection section, String title, String text) {
        this(tipId, section, title, text, null);
    }

    public SafetyTip(String tipId, SafetyTipSection section, String title, String text, String subsection) {
        this.tipId = requireText(tipId, "Tip ID");
        this.section = Objects.requireNonNull(section, "Tip section must not be null.");
        this.title = requireText(title, "Tip title");
        this.text = requireText(text, "Tip text");
        this.subsection = subsection == null ? null : requireText(subsection, "Tip subsection");
    }

    public String getTipId() {
        return tipId;
    }

    public SafetyTipSection getSection() {
        return section;
    }

    public String getTitle() {
        return title;
    }

    public String getText() {
        return text;
    }

    public String getSubsection() {
        return subsection;
    }

    public boolean matchesSection(String sectionName) {
        return sectionName != null && section.name().equalsIgnoreCase(sectionName.trim());
    }

    private static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new IllegalArgumentException(fieldName + " must not be blank.");
        }
        return value.trim();
    }
}

package com.airrs.web;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.server.ResponseStatusException;

import com.airrs.model.SafetyTip;
import com.airrs.model.SafetyTipSection;
import com.airrs.service.SafetyTipCatalog;

/**
 * Presents public Safety Hub sections without adding account or moderation requirements.
 */
@Controller
public class SafetyHubController {

    private static final Map<SafetyTipSection, String> TITLES = Map.of(
            SafetyTipSection.TIPS, "Tips",
            SafetyTipSection.AFTER_INCIDENT, "After an Incident",
            SafetyTipSection.YOUR_RIGHTS, "Your Rights",
            SafetyTipSection.MYTHS_FACTS, "Myths and Facts");

    private static final Map<SafetyTipSection, String> DESCRIPTIONS = Map.of(
            SafetyTipSection.TIPS, "Optional ideas for common situations. Choose only what feels useful to you.",
            SafetyTipSection.AFTER_INCIDENT, "A few options you may consider after an incident.",
            SafetyTipSection.YOUR_RIGHTS, "General information about protections under Philippine law.",
            SafetyTipSection.MYTHS_FACTS, "Clear, supportive information that does not blame the person harmed.");

    private final SafetyTipCatalog safetyTipCatalog;

    public SafetyHubController(SafetyTipCatalog safetyTipCatalog) {
        this.safetyTipCatalog = safetyTipCatalog;
    }

    @GetMapping("/safety-hub")
    public String safetyHub() {
        return "safety-hub";
    }

    @GetMapping("/safety-hub/{sectionSlug}")
    public String section(@PathVariable String sectionSlug, Model model) {
        SafetyTipSection section = sectionForSlug(sectionSlug);
        List<SafetyTip> tips = safetyTipCatalog.getTipsForSection(section);
        model.addAttribute("sectionTitle", TITLES.get(section));
        model.addAttribute("sectionDescription", DESCRIPTIONS.get(section));
        model.addAttribute("tipSection", section);
        model.addAttribute("tips", tips);
        if (section == SafetyTipSection.TIPS) {
            Map<String, List<SafetyTip>> tipGroups = tips.stream()
                    .collect(Collectors.groupingBy(
                            SafetyTip::getSubsection,
                            LinkedHashMap::new,
                            Collectors.toList()));
            model.addAttribute("tipGroups", tipGroups);
        }
        return "safety-hub-section";
    }

    private static SafetyTipSection sectionForSlug(String slug) {
        return switch (slug) {
            case "tips" -> SafetyTipSection.TIPS;
            case "after-an-incident" -> SafetyTipSection.AFTER_INCIDENT;
            case "your-rights" -> SafetyTipSection.YOUR_RIGHTS;
            case "myths-and-facts" -> SafetyTipSection.MYTHS_FACTS;
            default -> throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Safety Hub section not found.");
        };
    }
}

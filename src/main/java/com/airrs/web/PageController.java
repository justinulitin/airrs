package com.airrs.web;

import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.stream.Stream;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.airrs.model.HazardType;
import com.airrs.model.IncidentCategory;
import com.airrs.model.PlaceCatalog;
import com.airrs.model.PublicReportView;
import com.airrs.model.ReportType;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.service.ReportService;
import com.airrs.service.TrackingRateLimiter;

/**
 * Delivers the public AIRRS pages and binds anonymous report actions to the domain service.
 */
@Controller
public class PageController {

    private static final String ANONYMOUS_SESSION_TOKEN = "airrsAnonymousSessionToken";

    private final ReportService reportService;
    private final TrackingRateLimiter trackingRateLimiter;

    public PageController(ReportService reportService, TrackingRateLimiter trackingRateLimiter) {
        this.reportService = reportService;
        this.trackingRateLimiter = trackingRateLimiter;
    }

    @GetMapping("/")
    public String home(
            @RequestParam(required = false) String category,
            @RequestParam(required = false) String place,
            @RequestParam(name = "level", required = false) ThreatLevel level,
            Model model) {
        LocalDateTime now = LocalDateTime.now();
        model.addAttribute("feedItems", reportService.getFeed(category, place, level).stream()
                .map(report -> FeedItem.from(report, now))
                .toList());
        model.addAttribute("places", PlaceCatalog.getPlaces());
        model.addAttribute("feedCategories", feedCategories());
        model.addAttribute("threatLevels", List.of(ThreatLevel.values()));
        model.addAttribute("selectedCategory", category == null ? "" : category);
        model.addAttribute("selectedPlace", place == null ? "" : place);
        model.addAttribute("selectedLevel", level == null ? "" : level.name());
        model.addAttribute("showFeedFilters", true);
        return "home";
    }

    @GetMapping("/report")
    public String reportForm(Model model) {
        model.addAttribute("reportForm", new ReportSubmissionForm());
        addReportOptions(model);
        return "report-form";
    }

    @PostMapping("/report")
    public String submitReport(
            @Valid @ModelAttribute("reportForm") ReportSubmissionForm form,
            BindingResult bindingResult,
            Model model,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            addReportOptions(model);
            return "report-form";
        }

        try {
            String trackingCode = form.getReportType() == ReportType.INCIDENT
                    ? reportService.submitReport(
                            form.getDescription(),
                            form.getPlace(),
                            form.getCategory(),
                            null)
                    : reportService.submitReport(
                            form.getDescription(),
                            form.getPlace(),
                            form.getHazardType());
            redirectAttributes.addFlashAttribute("trackingCode", trackingCode);
            return "redirect:/report/success";
        } catch (InvalidReportException exception) {
            bindingResult.reject("invalidSubmission", exception.getMessage());
            addReportOptions(model);
            return "report-form";
        }
    }

    @GetMapping("/report/success")
    public String reportSuccess(@ModelAttribute("trackingCode") String trackingCode) {
        if (trackingCode == null || trackingCode.isBlank()) {
            return "redirect:/";
        }
        return "report-success";
    }

    @PostMapping("/reports/{reportId}/heard")
    public String corroborateReport(
            @PathVariable String reportId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        try {
            reportService.corroborateById(reportId, anonymousSessionToken(request));
            redirectAttributes.addFlashAttribute("feedbackMessage", "Your Heard response was added.");
        } catch (InvalidReportException | ReportNotFoundException exception) {
            redirectAttributes.addFlashAttribute("feedbackMessage", exception.getMessage());
        }
        return "redirect:/";
    }

    @PostMapping("/reports/{reportId}/flag")
    public String flagReport(
            @PathVariable String reportId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        try {
            reportService.flagById(reportId, anonymousSessionToken(request));
            redirectAttributes.addFlashAttribute("feedbackMessage", "Thanks. The post was flagged for review.");
        } catch (InvalidReportException | ReportNotFoundException exception) {
            redirectAttributes.addFlashAttribute("feedbackMessage", exception.getMessage());
        }
        return "redirect:/";
    }

    @GetMapping("/track")
    public String track(Model model) {
        model.addAttribute("trackingForm", new TrackingForm());
        return "track";
    }

    @PostMapping("/track")
    public String submitTrackingCode(
            @Valid @ModelAttribute("trackingForm") TrackingForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        if (bindingResult.hasErrors()) {
            return "track";
        }

        String trackingCode = form.getTrackingCode().trim().toUpperCase(Locale.ROOT);
        form.setTrackingCode(trackingCode);
        if (!trackingRateLimiter.tryAcquire(request.getSession(true))) {
            bindingResult.reject("tracking.rateLimit",
                    "Too many attempts. Please wait before trying again.");
            return "track";
        }

        try {
            PublicReportView report = reportService.getReportForTracking(trackingCode);
            redirectAttributes.addFlashAttribute("trackedReport", report);
            return "redirect:/track/result";
        } catch (ReportNotFoundException exception) {
            bindingResult.reject("tracking.notFound", "We couldn't find that code.");
            return "track";
        }
    }

    @GetMapping("/track/result")
    public String trackResult(Model model) {
        Object trackedReport = model.asMap().get("trackedReport");
        if (!(trackedReport instanceof PublicReportView report)) {
            return "redirect:/track";
        }
        model.addAttribute("statusStage", statusStage(report));
        model.addAttribute("dismissed", report.status() == Status.DISMISSED);
        return "track-result";
    }

    @GetMapping("/error-page")
    public String errorPage() {
        return "error";
    }

    private static void addReportOptions(Model model) {
        model.addAttribute("reportTypes", List.of(ReportType.values()));
        model.addAttribute("incidentCategories", List.of(IncidentCategory.values()));
        model.addAttribute("hazardTypes", List.of(HazardType.values()));
        model.addAttribute("places", PlaceCatalog.getPlaces());
    }

    private static List<String> feedCategories() {
        return Stream.concat(
                Arrays.stream(IncidentCategory.values()).map(Enum::name),
                Arrays.stream(HazardType.values()).map(Enum::name))
                .toList();
    }

    private static int statusStage(PublicReportView report) {
        return switch (report.status()) {
            case RECEIVED -> 0;
            case UNDER_REVIEW -> 1;
            case ACTION_TAKEN -> 2;
            case RESOLVED -> 3;
            case DISMISSED -> -1;
        };
    }

    private static String anonymousSessionToken(HttpServletRequest request) {
        HttpSession session = request.getSession(true);
        Object existingToken = session.getAttribute(ANONYMOUS_SESSION_TOKEN);
        if (existingToken instanceof String token) {
            return token;
        }
        String token = UUID.randomUUID().toString();
        session.setAttribute(ANONYMOUS_SESSION_TOKEN, token);
        return token;
    }
}

package com.airrs.web;

import java.util.List;
import java.util.Optional;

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

import com.airrs.config.StaffSession;
import com.airrs.model.Authority;
import com.airrs.model.AuthorityReportView;
import com.airrs.model.Role;
import com.airrs.model.Status;
import com.airrs.model.ThreatLevel;
import com.airrs.model.User;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.service.AuthService;
import com.airrs.service.AuthorityService;

/**
 * Handles staff sign-in and authority pages while delegating access and report rules to services.
 */
@Controller
public class StaffController {

    private final AuthService authService;
    private final AuthorityService authorityService;

    public StaffController(AuthService authService, AuthorityService authorityService) {
        this.authService = authService;
        this.authorityService = authorityService;
    }

    @GetMapping("/login")
    public String login(Model model) {
        if (!model.containsAttribute("loginForm")) {
            model.addAttribute("loginForm", new StaffLoginForm());
        }
        return "login";
    }

    @PostMapping("/login")
    public String authenticate(
            @Valid @ModelAttribute("loginForm") StaffLoginForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model) {
        if (bindingResult.hasErrors()) {
            return "login";
        }

        Optional<User> authenticatedUser = authService.login(form.getUsername(), form.getPassword());
        if (authenticatedUser.isEmpty()) {
            model.addAttribute("loginError", "Invalid username or password.");
            return "login";
        }

        HttpSession previousSession = request.getSession(false);
        if (previousSession != null) {
            previousSession.invalidate();
        }
        User user = authenticatedUser.get();
        HttpSession session = request.getSession(true);
        session.setAttribute(StaffSession.USER_ID, user.getUserId());
        session.setAttribute(StaffSession.ROLE, user.getRole().name());
        return user.getRole() == Role.AUTHORITY
                ? "redirect:/authority/dashboard"
                : "redirect:/admin/flagged";
    }

    @PostMapping("/logout")
    public String logout(HttpServletRequest request) {
        HttpSession session = request.getSession(false);
        if (session != null) {
            Object userId = session.getAttribute(StaffSession.USER_ID);
            if (userId instanceof String id) {
                authService.logoutById(id);
            }
            session.invalidate();
        }
        return "redirect:/";
    }

    @GetMapping("/authority/dashboard")
    public String authorityDashboard(
            @RequestParam(required = false) ThreatLevel urgency,
            @RequestParam(required = false) Status status,
            @RequestParam(required = false) String place,
            HttpServletRequest request,
            Model model) {
        Authority authority = currentAuthority(request);
        model.addAttribute("reports", authorityService.getReports(authority, urgency, status, place));
        model.addAttribute("recurrenceAlerts", authorityService.getAlerts(authority));
        model.addAttribute("hotspots", authorityService.getHotspotMatrix(authority));
        model.addAttribute("places", authorityService.getPlaces(authority));
        model.addAttribute("threatLevels", List.of(ThreatLevel.values()));
        model.addAttribute("statuses", List.of(Status.values()));
        model.addAttribute("selectedUrgency", urgency == null ? "" : urgency.name());
        model.addAttribute("selectedStatus", status == null ? "" : status.name());
        model.addAttribute("selectedPlace", place == null ? "" : place);
        return "authority-dashboard";
    }

    @GetMapping("/authority/report")
    public String oldAuthorityReportRoute() {
        return "redirect:/authority/dashboard";
    }

    @GetMapping("/authority/reports/{reportId}")
    public String authorityReport(
            @PathVariable String reportId,
            HttpServletRequest request,
            Model model) {
        Authority authority = currentAuthority(request);
        populateReport(model, authorityService.getReport(authority, reportId));
        return "authority-report";
    }

    @PostMapping("/authority/reports/{reportId}/status")
    public String updateStatus(
            @PathVariable String reportId,
            @Valid @ModelAttribute("statusForm") AuthorityStatusForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        Authority authority = currentAuthority(request);
        if (!bindingResult.hasErrors()) {
            try {
                authorityService.updateStatus(authority, reportId, form.getStatus());
                redirectAttributes.addFlashAttribute("feedbackMessage", "Report status updated.");
                return "redirect:/authority/reports/" + reportId;
            } catch (InvalidReportException exception) {
                bindingResult.reject("status.invalid", exception.getMessage());
            }
        }
        populateReport(model, authorityService.getReport(authority, reportId));
        return "authority-report";
    }

    @PostMapping("/authority/reports/{reportId}/threat-level")
    public String overrideThreatLevel(
            @PathVariable String reportId,
            @Valid @ModelAttribute("threatOverrideForm") ThreatOverrideForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        Authority authority = currentAuthority(request);
        if (!bindingResult.hasErrors()) {
            try {
                authorityService.overrideThreatLevel(
                        authority, reportId, form.getThreatLevel(), form.getReason());
                redirectAttributes.addFlashAttribute("feedbackMessage", "Threat level updated.");
                return "redirect:/authority/reports/" + reportId;
            } catch (InvalidReportException exception) {
                bindingResult.reject("level.invalid", exception.getMessage());
            }
        }
        populateReport(model, authorityService.getReport(authority, reportId));
        return "authority-report";
    }

    @PostMapping("/authority/reports/{reportId}/public-note")
    public String addPublicNote(
            @PathVariable String reportId,
            @Valid @ModelAttribute("publicNoteForm") PublicNoteForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        Authority authority = currentAuthority(request);
        if (!bindingResult.hasErrors()) {
            try {
                authorityService.addPublicNote(authority, reportId, form.getNote());
                redirectAttributes.addFlashAttribute("feedbackMessage", "Public update added.");
                return "redirect:/authority/reports/" + reportId;
            } catch (InvalidReportException exception) {
                bindingResult.reject("note.invalid", exception.getMessage());
            }
        }
        populateReport(model, authorityService.getReport(authority, reportId));
        return "authority-report";
    }

    private void populateReport(Model model, AuthorityReportView report) {
        model.addAttribute("report", report);
        model.addAttribute("statuses", List.of(Status.values()));
        model.addAttribute("threatLevels", List.of(ThreatLevel.values()));
        if (!model.containsAttribute("statusForm")) {
            model.addAttribute("statusForm", new AuthorityStatusForm());
        }
        if (!model.containsAttribute("threatOverrideForm")) {
            model.addAttribute("threatOverrideForm", new ThreatOverrideForm());
        }
        if (!model.containsAttribute("publicNoteForm")) {
            model.addAttribute("publicNoteForm", new PublicNoteForm());
        }
    }

    private static Authority currentAuthority(HttpServletRequest request) {
        Object user = request.getAttribute(StaffSession.AUTHENTICATED_USER);
        if (user instanceof Authority authority) {
            return authority;
        }
        throw new UnauthorizedAccessException("An authenticated authority is required for this page.");
    }
}

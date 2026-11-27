package com.airrs.web;

import java.util.List;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.servlet.mvc.support.RedirectAttributes;

import com.airrs.config.StaffSession;
import com.airrs.model.Admin;
import com.airrs.model.Authority;
import com.airrs.model.exception.InvalidReportException;
import com.airrs.model.exception.UnauthorizedAccessException;
import com.airrs.service.AdminService;

/**
 * Serves admin moderation and authority-account pages without exposing unflagged report browsing.
 */
@Controller
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/admin/flagged")
    public String flaggedPosts(HttpServletRequest request, Model model) {
        populateFlaggedPage(model, currentAdmin(request));
        return "admin-flagged";
    }

    @PostMapping("/admin/reports/{reportId}/keep")
    public String keepReport(
            @PathVariable String reportId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        adminService.keepReport(currentAdmin(request), reportId);
        redirectAttributes.addFlashAttribute("feedbackMessage", "Post kept. Its flags were cleared.");
        return "redirect:/admin/flagged";
    }

    @PostMapping("/admin/reports/{reportId}/remove")
    public String removeReport(
            @PathVariable String reportId,
            @Valid @ModelAttribute("moderationForm") ModerationForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        Admin admin = currentAdmin(request);
        if (!bindingResult.hasErrors()) {
            try {
                adminService.removeReport(admin, reportId, form.getReason());
                redirectAttributes.addFlashAttribute("feedbackMessage", "Post removed after moderation review.");
                return "redirect:/admin/flagged";
            } catch (InvalidReportException exception) {
                bindingResult.reject("moderation.invalid", exception.getMessage());
            }
        }
        populateFlaggedPage(model, admin);
        return "admin-flagged";
    }

    @PostMapping("/admin/comments/{commentId}/keep")
    public String keepComment(
            @PathVariable String commentId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        adminService.keepComment(currentAdmin(request), commentId);
        redirectAttributes.addFlashAttribute("feedbackMessage", "Post kept. Its flags were cleared.");
        return "redirect:/admin/flagged";
    }

    @PostMapping("/admin/comments/{commentId}/remove")
    public String removeComment(
            @PathVariable String commentId,
            @Valid @ModelAttribute("moderationForm") ModerationForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        Admin admin = currentAdmin(request);
        if (!bindingResult.hasErrors()) {
            try {
                adminService.removeComment(admin, commentId, form.getReason());
                redirectAttributes.addFlashAttribute("feedbackMessage", "Post removed after moderation review.");
                return "redirect:/admin/flagged";
            } catch (InvalidReportException exception) {
                bindingResult.reject("moderation.invalid", exception.getMessage());
            }
        }
        populateFlaggedPage(model, admin);
        return "admin-flagged";
    }

    @GetMapping("/admin/accounts")
    public String accounts(HttpServletRequest request, Model model) {
        populateAccountsPage(model, currentAdmin(request));
        return "admin-accounts";
    }

    @PostMapping("/admin/accounts")
    public String createAuthority(
            @Valid @ModelAttribute("authorityAccountForm") AuthorityAccountForm form,
            BindingResult bindingResult,
            HttpServletRequest request,
            Model model,
            RedirectAttributes redirectAttributes) {
        Admin admin = currentAdmin(request);
        if (!bindingResult.hasErrors()) {
            try {
                adminService.createAuthority(
                        admin,
                        form.getUsername(),
                        form.getTemporaryPassword(),
                        form.getAgency(),
                        form.getJurisdiction());
                redirectAttributes.addFlashAttribute("feedbackMessage", "Authority account created.");
                return "redirect:/admin/accounts";
            } catch (IllegalArgumentException exception) {
                bindingResult.reject("account.invalid", exception.getMessage());
            }
        }
        populateAccountsPage(model, admin);
        return "admin-accounts";
    }

    @PostMapping("/admin/accounts/{authorityId}/enable")
    public String enableAuthority(
            @PathVariable String authorityId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        adminService.setAuthorityEnabled(currentAdmin(request), authorityId, true);
        redirectAttributes.addFlashAttribute("feedbackMessage", "Authority account enabled.");
        return "redirect:/admin/accounts";
    }

    @PostMapping("/admin/accounts/{authorityId}/disable")
    public String disableAuthority(
            @PathVariable String authorityId,
            HttpServletRequest request,
            RedirectAttributes redirectAttributes) {
        adminService.setAuthorityEnabled(currentAdmin(request), authorityId, false);
        redirectAttributes.addFlashAttribute("feedbackMessage", "Authority account disabled.");
        return "redirect:/admin/accounts";
    }

    private void populateFlaggedPage(Model model, Admin admin) {
        model.addAttribute("flaggedPosts", adminService.getFlaggedPosts(admin));
        model.addAttribute("auditTrail", adminService.getAuditTrail(admin));
        if (!model.containsAttribute("moderationForm")) {
            model.addAttribute("moderationForm", new ModerationForm());
        }
    }

    private void populateAccountsPage(Model model, Admin admin) {
        List<Authority> authorities = adminService.getAuthorities(admin);
        model.addAttribute("authorities", authorities);
        if (!model.containsAttribute("authorityAccountForm")) {
            model.addAttribute("authorityAccountForm", new AuthorityAccountForm());
        }
    }

    private static Admin currentAdmin(HttpServletRequest request) {
        Object user = request.getAttribute(StaffSession.AUTHENTICATED_USER);
        if (user instanceof Admin admin) {
            return admin;
        }
        throw new UnauthorizedAccessException("An authenticated admin is required for this page.");
    }
}

package com.airrs.web;

import jakarta.servlet.RequestDispatcher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.boot.web.servlet.error.ErrorController;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.RequestMapping;

/**
 * Renders generic, privacy-safe error pages while retaining the shared emergency contacts.
 */
@Controller
public class FriendlyErrorController implements ErrorController {

    @RequestMapping("/error")
    public String error(
            HttpServletRequest request,
            HttpServletResponse response,
            Model model) {
        Object statusCode = request.getAttribute(RequestDispatcher.ERROR_STATUS_CODE);
        int status = statusCode instanceof Integer code
                ? code
                : HttpStatus.INTERNAL_SERVER_ERROR.value();
        response.setStatus(status);
        model.addAttribute("errorStatus", status);
        return "error";
    }
}

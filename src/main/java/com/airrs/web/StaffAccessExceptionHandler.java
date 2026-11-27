package com.airrs.web;

import org.springframework.http.HttpStatus;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.ControllerAdvice;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.ResponseStatus;

import com.airrs.model.exception.ReportNotFoundException;
import com.airrs.model.exception.UnauthorizedAccessException;

/**
 * Presents safe, friendly responses when protected staff requests are denied or missing.
 */
@ControllerAdvice
public class StaffAccessExceptionHandler {

    @ExceptionHandler(UnauthorizedAccessException.class)
    @ResponseStatus(HttpStatus.FORBIDDEN)
    public String accessDenied() {
        return "access-denied";
    }

    @ExceptionHandler(ReportNotFoundException.class)
    @ResponseStatus(HttpStatus.NOT_FOUND)
    public String reportNotFound(Model model) {
        model.addAttribute("errorStatus", HttpStatus.NOT_FOUND.value());
        return "error";
    }
}

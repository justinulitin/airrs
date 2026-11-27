package com.airrs.web;

import jakarta.validation.constraints.NotNull;

import com.airrs.model.Status;

/**
 * Validates an authority's selected report lifecycle status before a service update.
 */
public class AuthorityStatusForm {

    @NotNull(message = "Choose a report status.")
    private Status status;

    public Status getStatus() {
        return status;
    }

    public void setStatus(Status status) {
        this.status = status;
    }
}

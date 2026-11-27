package com.airrs.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validates the temporary credentials and routing details for a new authority account.
 */
public class AuthorityAccountForm {

    @NotBlank(message = "Enter a username.")
    @Size(min = 3, max = 50, message = "Username must be between 3 and 50 characters.")
    private String username;

    @NotBlank(message = "Enter a temporary password.")
    @Size(max = 72, message = "Temporary password must be 72 characters or fewer.")
    private String temporaryPassword;

    @NotBlank(message = "Enter the authority agency.")
    @Size(max = 100, message = "Agency must be 100 characters or fewer.")
    private String agency;

    @NotBlank(message = "Enter the authority jurisdiction.")
    @Size(max = 100, message = "Jurisdiction must be 100 characters or fewer.")
    private String jurisdiction;

    public String getUsername() {
        return username;
    }

    public void setUsername(String username) {
        this.username = username;
    }

    public String getTemporaryPassword() {
        return temporaryPassword;
    }

    public void setTemporaryPassword(String temporaryPassword) {
        this.temporaryPassword = temporaryPassword;
    }

    public String getAgency() {
        return agency;
    }

    public void setAgency(String agency) {
        this.agency = agency;
    }

    public String getJurisdiction() {
        return jurisdiction;
    }

    public void setJurisdiction(String jurisdiction) {
        this.jurisdiction = jurisdiction;
    }
}

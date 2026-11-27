package com.airrs.web;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Validates authority notes that will be sanitized and shown to the anonymous reporter.
 */
public class PublicNoteForm {

    @NotBlank(message = "Write a public update.")
    @Size(max = 1000, message = "The update must be 1000 characters or fewer.")
    private String note;

    public String getNote() {
        return note;
    }

    public void setNote(String note) {
        this.note = note;
    }
}

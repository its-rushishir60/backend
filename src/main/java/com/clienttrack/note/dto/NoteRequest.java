package com.clienttrack.note.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record NoteRequest(
        @NotBlank(message = "Note cannot be empty") @Size(max = 5000, message = "Note is too long") String note) {
}

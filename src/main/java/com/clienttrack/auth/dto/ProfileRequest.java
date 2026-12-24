package com.clienttrack.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ProfileRequest(
        @NotBlank(message = "Name is required") @Size(max = 100, message = "Name is too long") String name,
        @NotBlank(message = "Email is required") @Email(message = "Enter a valid email")
        @Size(max = 190, message = "Email is too long") String email,
        /* Needed only when the email changes. */
        @Size(max = 200) String currentPassword) {
}

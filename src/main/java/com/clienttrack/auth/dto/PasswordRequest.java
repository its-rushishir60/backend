package com.clienttrack.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PasswordRequest(
        @NotBlank(message = "Current password is required") @Size(max = 200) String currentPassword,
        @NotBlank(message = "New password is required") @Size(max = 200) String newPassword) {
}

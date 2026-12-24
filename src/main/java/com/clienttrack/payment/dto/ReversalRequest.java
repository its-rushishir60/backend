package com.clienttrack.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReversalRequest(
        @NotNull Long version,
        @NotBlank(message = "Give a reason for the reversal") @Size(max = 500) String reason) {
}

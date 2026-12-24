package com.clienttrack.client.dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClientRequest(
        @NotBlank(message = "Full name is required") @Size(max = 150) String fullName,
        @Email(message = "Enter a valid email") @Size(max = 190) String email,
        @NotBlank(message = "Mobile number is required")
        @Pattern(regexp = PHONE, message = "Enter a valid mobile number") String phone,
        @Pattern(regexp = "^$|" + PHONE, message = "Enter a valid number") String alternatePhone,
        @Size(max = 150) String companyName,
        @Size(max = 100) String businessType,
        @Size(max = 500) String address,
        @Size(max = 100) String city,
        @Size(max = 100) String state,
        @Size(max = 100) String country,
        @Size(max = 12) String pincode,
        @NotNull(message = "Registration date is required") LocalDate registrationDate,
        @NotNull(message = "Agreed amount is required")
        @DecimalMin(value = "0", message = "Amount cannot be negative")
        @Digits(integer = 13, fraction = 2, message = "Use at most 2 decimal places") BigDecimal agreedAmount,
        @Size(max = 5000) String description,
        @Size(max = 5000) String notes,
        /* Required on update, to detect edits made from a stale page. */
        Long version) {

    static final String PHONE = "^\\+?[0-9 ()-]{7,20}$";
}

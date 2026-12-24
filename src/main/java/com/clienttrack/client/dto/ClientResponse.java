package com.clienttrack.client.dto;

import com.clienttrack.client.entity.Client;
import com.clienttrack.payment.service.PaymentProgress;
import com.clienttrack.payment.service.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ClientResponse(
        Long id, String clientCode, String fullName, String email, String phone, String alternatePhone,
        String companyName, String businessType, String address, String city, String state, String country,
        String pincode, boolean hasImage, LocalDate registrationDate, BigDecimal agreedAmount,
        String description, String notes, boolean archived, long version,
        BigDecimal received, BigDecimal remaining, BigDecimal percentage, PaymentStatus status) {

    public static ClientResponse from(Client c, BigDecimal received) {
        PaymentProgress p = PaymentProgress.of(c.getAgreedAmount(), received);
        return new ClientResponse(c.getId(), c.getClientCode(), c.getFullName(), c.getEmail(), c.getPhone(),
                c.getAlternatePhone(), c.getCompanyName(), c.getBusinessType(), c.getAddress(), c.getCity(),
                c.getState(), c.getCountry(), c.getPincode(), c.getProfileImage() != null,
                c.getRegistrationDate(), c.getAgreedAmount(), c.getDescription(), c.getNotes(), c.isArchived(),
                c.getVersion(), p.received(), p.remaining(), p.percentage(), p.status());
    }
}

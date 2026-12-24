package com.clienttrack.dashboard.dto;

import java.math.BigDecimal;

public record Outstanding(Long id, String clientCode, String fullName, BigDecimal remaining) {
}

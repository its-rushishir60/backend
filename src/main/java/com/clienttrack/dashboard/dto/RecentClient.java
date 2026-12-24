package com.clienttrack.dashboard.dto;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record RecentClient(Long id, String clientCode, String fullName, BigDecimal agreed, LocalDateTime createdAt) {
}

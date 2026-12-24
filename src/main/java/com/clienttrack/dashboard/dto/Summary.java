package com.clienttrack.dashboard.dto;

import java.math.BigDecimal;

public record Summary(long totalClients, long activeClients, long archivedClients, long completed, long partiallyPaid,
                      long notStarted, BigDecimal totalAgreed, BigDecimal totalReceived, BigDecimal totalRemaining) {
}

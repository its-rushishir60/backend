package com.clienttrack.dashboard.dto;

import java.math.BigDecimal;

public record MonthTotal(int year, int month, BigDecimal total) {
}

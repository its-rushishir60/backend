package com.clienttrack.dashboard.dto;

import java.math.BigDecimal;
import java.util.List;

public record Analytics(List<Month> monthly, List<Bucket> completion) {

    /** month is yyyy-MM */
    public record Month(String month, BigDecimal total) {
    }

    public record Bucket(String label, long clients) {
    }
}

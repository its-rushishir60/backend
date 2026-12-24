package com.clienttrack.report.dto;

import java.util.List;

/**
 * One shape for every report, so the screen, PDF and Excel always show the same figures.
 * Cells are String, Long or BigDecimal (money).
 */
public record Report(String title, String period, List<Figure> summary, List<String> columns,
                     List<List<Object>> rows) {

    public record Figure(String label, Object value) {
    }
}

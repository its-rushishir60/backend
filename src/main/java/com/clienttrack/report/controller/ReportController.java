package com.clienttrack.report.controller;

import com.clienttrack.common.exception.BusinessRuleException;
import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.report.dto.Report;
import com.clienttrack.report.service.ReportExporter;
import com.clienttrack.report.service.ReportService;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/reports")
public class ReportController {

    private static final String XLSX = "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet";

    private final ReportService reports;
    private final ReportExporter exporter;

    public ReportController(ReportService reports, ReportExporter exporter) {
        this.reports = reports;
        this.exporter = exporter;
    }

    @GetMapping("/clients")
    ResponseEntity<?> clients(@RequestParam(required = false) LocalDate from,
                              @RequestParam(required = false) LocalDate to,
                              @RequestParam(defaultValue = "json") String format) {
        return send(reports.clients(from, to), "clients", format);
    }

    @GetMapping("/payments")
    ResponseEntity<?> payments(@RequestParam(required = false) LocalDate from,
                               @RequestParam(required = false) LocalDate to,
                               @RequestParam(required = false) Long clientId,
                               @RequestParam(defaultValue = "json") String format) {
        return send(reports.payments(from, to, clientId), "payments", format);
    }

    @GetMapping("/payment-summary")
    ResponseEntity<?> summary(@RequestParam(required = false) LocalDate from,
                              @RequestParam(required = false) LocalDate to,
                              @RequestParam(defaultValue = "json") String format) {
        return send(reports.summary(from, to), "payment-summary", format);
    }

    private ResponseEntity<?> send(Report report, String name, String format) {
        return switch (format) {
            case "json" -> ResponseEntity.ok(ApiResponse.of(report));
            case "pdf" -> file(exporter.pdf(report), MediaType.APPLICATION_PDF_VALUE, name + ".pdf");
            case "xlsx" -> file(exporter.xlsx(report), XLSX, name + ".xlsx");
            default -> throw new BusinessRuleException("BAD_FORMAT", "Format must be json, pdf or xlsx");
        };
    }

    private static ResponseEntity<byte[]> file(byte[] content, String type, String name) {
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(type))
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=\"clienttrack-" + LocalDate.now() + "-" + name + "\"")
                .cacheControl(CacheControl.noStore())
                .body(content);
    }
}

package com.clienttrack.payment.controller;

import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.payment.dto.AuditResponse;
import com.clienttrack.payment.dto.CorrectionRequest;
import com.clienttrack.payment.dto.PaymentRequest;
import com.clienttrack.payment.dto.PaymentResponse;
import com.clienttrack.payment.dto.ReversalRequest;
import com.clienttrack.payment.entity.PaymentMethod;
import com.clienttrack.payment.service.PaymentService;
import com.clienttrack.security.AdminPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.time.LocalDate;
import java.util.List;

/** There is deliberately no delete: a wrong payment is corrected or reversed. */
@RestController
public class PaymentController {

    private final PaymentService service;

    public PaymentController(PaymentService service) {
        this.service = service;
    }

    @PostMapping(value = "/api/payments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<PaymentResponse> create(@Valid @RequestPart("payment") PaymentRequest payment,
                                        @RequestPart(value = "files", required = false) List<MultipartFile> files,
                                        @RequestHeader("Idempotency-Key") String key,
                                        @AuthenticationPrincipal AdminPrincipal admin) {
        return ApiResponse.of(service.create(payment, files, key, admin.id()));
    }

    @GetMapping({"/api/payments", "/api/payments/client/{clientId}", "/api/clients/{clientId}/payments"})
    ApiResponse<List<PaymentResponse>> list(
            @PathVariable(required = false) Long clientId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return ApiResponse.of(service.list(clientId, q, method, from, to, page, size));
    }

    @GetMapping("/api/payments/{id}")
    ApiResponse<PaymentResponse> get(@PathVariable Long id) {
        return ApiResponse.of(service.get(id));
    }

    @PutMapping("/api/payments/{id}")
    ApiResponse<PaymentResponse> correct(@PathVariable Long id, @Valid @RequestBody CorrectionRequest request,
                                         @AuthenticationPrincipal AdminPrincipal admin) {
        return ApiResponse.of(service.correct(id, request, admin.id()));
    }

    @PostMapping("/api/payments/{id}/reverse")
    ApiResponse<PaymentResponse> reverse(@PathVariable Long id, @Valid @RequestBody ReversalRequest request,
                                         @AuthenticationPrincipal AdminPrincipal admin) {
        return ApiResponse.of(service.reverse(id, request, admin.id()));
    }

    @PostMapping(value = "/api/payments/{id}/attachments", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ApiResponse<PaymentResponse> addFiles(@PathVariable Long id,
                                          @RequestPart(value = "files", required = false) List<MultipartFile> files,
                                          @RequestParam(required = false) Long replaces,
                                          @RequestParam(required = false) String reason,
                                          @AuthenticationPrincipal AdminPrincipal admin) {
        return ApiResponse.of(service.addFiles(id, files, replaces, reason, admin.id()));
    }

    @GetMapping("/api/payments/{id}/attachments")
    ApiResponse<List<PaymentResponse.File>> files(@PathVariable Long id) {
        return ApiResponse.of(service.allFiles(id));
    }

    @DeleteMapping("/api/attachments/{attachmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void removeFile(@PathVariable Long attachmentId, @RequestParam(required = false) String reason,
                    @AuthenticationPrincipal AdminPrincipal admin) {
        service.removeFile(attachmentId, reason, admin.id());
    }

    @GetMapping("/api/payments/{id}/audit")
    ApiResponse<List<AuditResponse>> audit(@PathVariable Long id) {
        return ApiResponse.of(service.history(id));
    }
}

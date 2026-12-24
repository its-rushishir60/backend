package com.clienttrack.attachment.controller;

import com.clienttrack.attachment.service.AttachmentService;
import com.clienttrack.attachment.service.GalleryService;
import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.payment.entity.PaymentMethod;
import org.springframework.http.CacheControl;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/attachments")
public class AttachmentController {

    private final AttachmentService service;

    private final GalleryService gallery;

    public AttachmentController(AttachmentService service, GalleryService gallery) {
        this.service = service;
        this.gallery = gallery;
    }

    @GetMapping
    ApiResponse<List<GalleryService.Item>> gallery(
            @RequestParam(required = false) Long clientId,
            @RequestParam(required = false) String q,
            @RequestParam(required = false) PaymentMethod method,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "24") int size) {
        return ApiResponse.of(gallery.search(clientId, q, method, from, to, page, size));
    }

    @GetMapping("/{id}")
    ResponseEntity<byte[]> get(@PathVariable Long id, @RequestParam(defaultValue = "false") boolean download) {
        AttachmentService.Download file = service.download(id);
        ContentDisposition disposition = (download ? ContentDisposition.attachment() : ContentDisposition.inline())
                .filename(file.name(), StandardCharsets.UTF_8).build();
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(file.mediaType()))
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .cacheControl(CacheControl.noStore())
                .body(file.content());
    }
}

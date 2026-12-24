package com.clienttrack.client.controller;

import com.clienttrack.client.dto.ActivityResponse;
import com.clienttrack.client.dto.ClientRequest;
import com.clienttrack.client.dto.ClientResponse;
import com.clienttrack.client.dto.ClientSummary;
import com.clienttrack.client.service.ClientService;
import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.payment.service.PaymentStatus;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/clients")
public class ClientController {

    private final ClientService service;

    public ClientController(ClientService service) {
        this.service = service;
    }

    @GetMapping
    ApiResponse<List<ClientResponse>> list(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) PaymentStatus status,
            @RequestParam(defaultValue = "false") boolean archived,
            @RequestParam(required = false) LocalDate from,
            @RequestParam(required = false) LocalDate to,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(defaultValue = "createdAt") String sort,
            @RequestParam(defaultValue = "false") boolean asc) {
        return ApiResponse.of(service.list(q, status, archived, from, to, page, size, sort, asc));
    }

    @GetMapping("/{id}")
    ApiResponse<ClientResponse> get(@PathVariable Long id) {
        return ApiResponse.of(service.get(id));
    }

    @GetMapping("/{id}/summary")
    ApiResponse<ClientSummary> summary(@PathVariable Long id) {
        return ApiResponse.of(service.summary(id));
    }

    @GetMapping("/{id}/activity")
    ApiResponse<List<ActivityResponse>> activity(@PathVariable Long id,
                                                 @RequestParam(defaultValue = "0") int page,
                                                 @RequestParam(defaultValue = "20") int size) {
        return ApiResponse.of(service.timeline(id, page, size));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<ClientResponse> create(@Valid @RequestBody ClientRequest request) {
        return ApiResponse.of(service.create(request));
    }

    @PutMapping("/{id}")
    ApiResponse<ClientResponse> update(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        return ApiResponse.of(service.update(id, request));
    }

    @PatchMapping("/{id}/archive")
    ApiResponse<ClientResponse> archive(@PathVariable Long id,
                                        @RequestParam(defaultValue = "true") boolean archived) {
        return ApiResponse.of(service.setArchived(id, archived));
    }

    @PutMapping(value = "/{id}/profile-image", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    ApiResponse<ClientResponse> upload(@PathVariable Long id, @RequestPart("file") MultipartFile file)
            throws IOException {
        return ApiResponse.of(service.setImage(id, file.getBytes()));
    }

    @GetMapping("/{id}/profile-image")
    ResponseEntity<byte[]> image(@PathVariable Long id) {
        ClientService.Image image = service.image(id);
        return ResponseEntity.ok()
                .contentType(MediaType.parseMediaType(image.mediaType()))
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(image.content());
    }
}

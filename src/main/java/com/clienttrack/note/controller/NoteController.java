package com.clienttrack.note.controller;

import com.clienttrack.common.response.ApiResponse;
import com.clienttrack.note.dto.NoteRequest;
import com.clienttrack.note.dto.NoteResponse;
import com.clienttrack.note.service.NoteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/clients/{clientId}/notes")
public class NoteController {

    private final NoteService service;

    public NoteController(NoteService service) {
        this.service = service;
    }

    @GetMapping
    ApiResponse<List<NoteResponse>> list(@PathVariable Long clientId) {
        return ApiResponse.of(service.list(clientId));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<NoteResponse> add(@PathVariable Long clientId, @Valid @RequestBody NoteRequest request) {
        return ApiResponse.of(service.add(clientId, request.note()));
    }

    @PutMapping("/{noteId}")
    ApiResponse<NoteResponse> edit(@PathVariable Long clientId, @PathVariable Long noteId,
                                   @Valid @RequestBody NoteRequest request) {
        return ApiResponse.of(service.edit(clientId, noteId, request.note()));
    }

    @DeleteMapping("/{noteId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable Long clientId, @PathVariable Long noteId) {
        service.delete(clientId, noteId);
    }
}

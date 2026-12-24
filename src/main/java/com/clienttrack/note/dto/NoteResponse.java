package com.clienttrack.note.dto;

import com.clienttrack.note.entity.ClientNote;

import java.time.LocalDateTime;

public record NoteResponse(Long id, String note, LocalDateTime createdAt, LocalDateTime updatedAt) {

    public static NoteResponse from(ClientNote n) {
        return new NoteResponse(n.getId(), n.getNote(), n.getCreatedAt(), n.getUpdatedAt());
    }
}

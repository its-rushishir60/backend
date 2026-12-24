package com.clienttrack.note.service;

import com.clienttrack.activity.entity.ActivityType;
import com.clienttrack.activity.entity.ClientActivityLog;
import com.clienttrack.activity.repository.ClientActivityLogRepository;
import com.clienttrack.client.entity.Client;
import com.clienttrack.client.repository.ClientRepository;
import com.clienttrack.common.exception.ResourceNotFoundException;
import com.clienttrack.note.dto.NoteResponse;
import com.clienttrack.note.entity.ClientNote;
import com.clienttrack.note.repository.ClientNoteRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional
public class NoteService {

    private final ClientRepository clients;
    private final ClientNoteRepository notes;
    private final ClientActivityLogRepository activity;

    public NoteService(ClientRepository clients, ClientNoteRepository notes, ClientActivityLogRepository activity) {
        this.clients = clients;
        this.notes = notes;
        this.activity = activity;
    }

    @Transactional(readOnly = true)
    public List<NoteResponse> list(Long clientId) {
        client(clientId);
        return notes.findByClientIdAndDeletedAtIsNullOrderByCreatedAtDesc(clientId).stream()
                .map(NoteResponse::from).toList();
    }

    public NoteResponse add(Long clientId, String text) {
        Client client = client(clientId);
        ClientNote note = notes.saveAndFlush(new ClientNote(client, text.trim()));
        log(client, ActivityType.NOTE_ADDED, "Note added");
        return NoteResponse.from(note);
    }

    public NoteResponse edit(Long clientId, Long noteId, String text) {
        ClientNote note = note(clientId, noteId);
        note.setNote(text.trim());
        notes.flush();
        log(note.getClient(), ActivityType.NOTE_UPDATED, "Note edited");
        return NoteResponse.from(note);
    }

    /** The row is kept and only marked as deleted. */
    public void delete(Long clientId, Long noteId) {
        ClientNote note = note(clientId, noteId);
        note.markDeleted();
        log(note.getClient(), ActivityType.NOTE_DELETED, "Note deleted");
    }

    private Client client(Long id) {
        return clients.findById(id).orElseThrow(() -> new ResourceNotFoundException("Client", id));
    }

    private ClientNote note(Long clientId, Long noteId) {
        return notes.findByIdAndClientIdAndDeletedAtIsNull(noteId, clientId)
                .orElseThrow(() -> new ResourceNotFoundException("Note", noteId));
    }

    private void log(Client client, ActivityType type, String description) {
        activity.save(new ClientActivityLog(client, type, description));
    }
}

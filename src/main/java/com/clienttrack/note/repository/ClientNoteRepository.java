package com.clienttrack.note.repository;

import com.clienttrack.note.entity.ClientNote;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ClientNoteRepository extends JpaRepository<ClientNote, Long> {

    List<ClientNote> findByClientIdAndDeletedAtIsNullOrderByCreatedAtDesc(Long clientId);

    Optional<ClientNote> findByIdAndClientIdAndDeletedAtIsNull(Long id, Long clientId);
}

package com.clienttrack.activity.repository;

import com.clienttrack.activity.entity.ClientActivityLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClientActivityLogRepository extends JpaRepository<ClientActivityLog, Long> {

    @EntityGraph(attributePaths = "client")
    List<ClientActivityLog> findTop15ByOrderByCreatedAtDescIdDesc();

    Page<ClientActivityLog> findByClientIdOrderByCreatedAtDesc(Long clientId, Pageable pageable);
}

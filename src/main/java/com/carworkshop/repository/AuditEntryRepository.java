package com.carworkshop.repository;

import com.carworkshop.model.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long> {

    List<AuditEntry> findByEntityTypeAndEntityIdOrderByPerformedAtDesc(String entityType, String entityId);

    List<AuditEntry> findByPerformedByOrderByPerformedAtDesc(String performedBy);

    List<AuditEntry> findByPerformedAtBetweenOrderByPerformedAtDesc(LocalDateTime from, LocalDateTime to);
}

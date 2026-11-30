package com.carworkshop.repository;

import com.carworkshop.model.AuditEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.time.LocalDateTime;
import java.util.List;

/** Filters for the audit log view (F9) are built as Specifications in AuditLogService: no SQL strings. */
public interface AuditEntryRepository extends JpaRepository<AuditEntry, Long>, JpaSpecificationExecutor<AuditEntry> {

    List<AuditEntry> findByEntityTypeAndEntityIdOrderByPerformedAtDesc(String entityType, String entityId);

    List<AuditEntry> findByPerformedByOrderByPerformedAtDesc(String performedBy);

    List<AuditEntry> findByPerformedAtBetweenOrderByPerformedAtDesc(LocalDateTime from, LocalDateTime to);
}

package com.carworkshop.service;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.AuditEntry;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.repository.AuditEntryRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * Writes the audit log: who changed what, and when.
 * Everyone calls this when a cost, quote, budget, rate or approval changes.
 *
 * Example:
 *   auditService.recordFieldChange("Quote", quote.getCode(), "amount", oldAmount, newAmount, currentUser);
 */
@Service
@Transactional
public class AuditService {

    public static final String SYSTEM_USER = "system";

    private final AuditEntryRepository auditEntryRepository;
    private final Clock clock;

    public AuditService(AuditEntryRepository auditEntryRepository, Clock clock) {
        this.auditEntryRepository = auditEntryRepository;
        this.clock = clock;
    }

    public AuditEntry record(String entityType, String entityId, AuditAction action, String fieldName,
                             Object oldValue, Object newValue, String performedBy) {
        AuditEntry entry = new AuditEntry(entityType, entityId, action, fieldName,
                asText(oldValue), asText(newValue), resolveUser(performedBy), LocalDateTime.now(clock));
        return auditEntryRepository.save(entry);
    }

    public AuditEntry recordCreation(String entityType, String entityId, String performedBy) {
        return record(entityType, entityId, AuditAction.CREATED, null, null, null, performedBy);
    }

    /** Writes nothing (and returns empty) when the value did not really change. */
    public Optional<AuditEntry> recordFieldChange(String entityType, String entityId, String fieldName,
                                                  Object oldValue, Object newValue, String performedBy) {
        if (sameValue(oldValue, newValue)) {
            return Optional.empty();
        }
        return Optional.of(record(entityType, entityId, AuditAction.UPDATED, fieldName,
                oldValue, newValue, performedBy));
    }

    public AuditEntry recordStatusChange(String entityType, String entityId, Enum<?> from, Enum<?> to,
                                         String performedBy) {
        return record(entityType, entityId, AuditAction.STATUS_CHANGED, "status", from, to, performedBy);
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> getHistory(String entityType, String entityId) {
        return auditEntryRepository.findByEntityTypeAndEntityIdOrderByPerformedAtDesc(entityType, entityId);
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> getActionsBy(String username) {
        return auditEntryRepository.findByPerformedByOrderByPerformedAtDesc(username);
    }

    @Transactional(readOnly = true)
    public List<AuditEntry> getEntriesBetween(LocalDateTime from, LocalDateTime to) {
        if (from == null || to == null || from.isAfter(to)) {
            throw new InvalidRequestException("The 'from' date must be before the 'to' date");
        }
        return auditEntryRepository.findByPerformedAtBetweenOrderByPerformedAtDesc(from, to);
    }

    /** 200 and 200.00 are the same amount, even though BigDecimal.equals() says otherwise. */
    public static boolean sameValue(Object oldValue, Object newValue) {
        if (oldValue instanceof BigDecimal oldAmount && newValue instanceof BigDecimal newAmount) {
            return oldAmount.compareTo(newAmount) == 0;
        }
        return Objects.equals(oldValue, newValue);
    }

    private static String asText(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal amount) {
            return amount.toPlainString();
        }
        return value.toString();
    }

    private static String resolveUser(String performedBy) {
        return (performedBy == null || performedBy.isBlank()) ? SYSTEM_USER : performedBy.trim();
    }
}

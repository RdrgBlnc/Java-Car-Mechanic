package com.carworkshop.dto.response;

import com.carworkshop.model.AuditEntry;
import com.carworkshop.model.enums.AuditAction;

import java.time.LocalDateTime;

/** One line of the audit log: who changed what, from which value to which value, and when. */
public record AuditEntryResponse(
        Long id,
        LocalDateTime performedAt,
        String performedBy,
        String entityType,
        String entityId,
        AuditAction action,
        String fieldName,
        String oldValue,
        String newValue
) {

    public static AuditEntryResponse from(AuditEntry entry) {
        return new AuditEntryResponse(entry.getId(), entry.getPerformedAt(), entry.getPerformedBy(),
                entry.getEntityType(), entry.getEntityId(), entry.getAction(), entry.getFieldName(),
                entry.getOldValue(), entry.getNewValue());
    }
}

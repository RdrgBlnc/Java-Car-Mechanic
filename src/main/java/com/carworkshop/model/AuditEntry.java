package com.carworkshop.model;

import com.carworkshop.model.enums.AuditAction;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * One line of the audit log: who changed what, when, from which value to which value.
 * Immutable: an audit entry is never edited after it is written.
 */
@Entity
@Table(name = "audit_log")
public class AuditEntry {

    private static final int MAX_VALUE_LENGTH = 255;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** e.g. "Customer", "RepairOrder", "Quote". */
    @Column(nullable = false, length = 40)
    private String entityType;

    /** The business code of the changed record, e.g. "CUS-0001". */
    @Column(nullable = false, length = 40)
    private String entityId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AuditAction action;

    @Column(length = 60)
    private String fieldName;

    @Column(length = MAX_VALUE_LENGTH)
    private String oldValue;

    @Column(length = MAX_VALUE_LENGTH)
    private String newValue;

    @Column(nullable = false, length = 60)
    private String performedBy;

    @Column(nullable = false)
    private LocalDateTime performedAt;

    /** Required by JPA only. */
    protected AuditEntry() {
    }

    public AuditEntry(String entityType, String entityId, AuditAction action, String fieldName,
                      String oldValue, String newValue, String performedBy, LocalDateTime performedAt) {
        this.entityType = requireText(entityType, "Entity type");
        this.entityId = requireText(entityId, "Entity id");
        this.action = requireNonNull(action, "Audit action");
        this.fieldName = optionalText(fieldName);
        this.oldValue = truncate(oldValue);
        this.newValue = truncate(newValue);
        this.performedBy = requireText(performedBy, "Performed by");
        this.performedAt = requireNonNull(performedAt, "Performed at");
    }

    private static String truncate(String value) {
        if (value == null || value.length() <= MAX_VALUE_LENGTH) {
            return value;
        }
        return value.substring(0, MAX_VALUE_LENGTH - 3) + "...";
    }

    public Long getId() {
        return id;
    }

    public String getEntityType() {
        return entityType;
    }

    public String getEntityId() {
        return entityId;
    }

    public AuditAction getAction() {
        return action;
    }

    public String getFieldName() {
        return fieldName;
    }

    public String getOldValue() {
        return oldValue;
    }

    public String getNewValue() {
        return newValue;
    }

    public String getPerformedBy() {
        return performedBy;
    }

    public LocalDateTime getPerformedAt() {
        return performedAt;
    }
}

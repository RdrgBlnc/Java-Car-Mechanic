package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Duration;
import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * An edit lock on one record (F8), e.g. recordType "RepairOrder", recordId "RO-1001".
 * Only the holder can edit; everyone else gets read-only access until it is released or expires.
 *
 * The unique constraint guarantees at most one lock row per record, even if two users try
 * to lock at the same moment. {@code @Version} stops two transactions from taking over
 * the same expired lock at once.
 */
@Entity
@Table(name = "record_locks",
        uniqueConstraints = @UniqueConstraint(name = "uk_record_lock_record",
                columnNames = {"record_type", "record_id"}))
public class RecordLock {

    public static final Duration DEFAULT_TIMEOUT = Duration.ofMinutes(15);

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "record_type", nullable = false, length = 40)
    private String recordType;

    @Column(name = "record_id", nullable = false, length = 40)
    private String recordId;

    @Column(nullable = false, length = 40)
    private String lockedBy;

    @Column(nullable = false)
    private LocalDateTime acquiredAt;

    @Column(nullable = false)
    private LocalDateTime expiresAt;

    @Version
    private long version;

    /** Required by JPA only. */
    protected RecordLock() {
    }

    public RecordLock(String recordType, String recordId, String lockedBy, LocalDateTime now, Duration timeout) {
        this.recordType = requireText(recordType, "Record type");
        this.recordId = requireText(recordId, "Record ID");
        grantTo(lockedBy, now, timeout);
    }

    /** True from the expiry moment onwards. */
    public boolean isExpired(LocalDateTime now) {
        return !now.isBefore(expiresAt);
    }

    public boolean isHeldBy(String username) {
        return lockedBy.equalsIgnoreCase(username);
    }

    /** Active and held by someone else: the caller only gets read-only access. */
    public boolean blocks(String username, LocalDateTime now) {
        return !isExpired(now) && !isHeldBy(username);
    }

    /** The holder keeps working: the 15 minutes start again. */
    public void renew(LocalDateTime now, Duration timeout) {
        requireNonNull(now, "Current time");
        this.expiresAt = now.plus(requireNonNull(timeout, "Lock timeout"));
    }

    /** An expired lock is taken over by a new user. The service checks it is expired first. */
    public void takeOver(String newHolder, LocalDateTime now, Duration timeout) {
        grantTo(newHolder, now, timeout);
    }

    private void grantTo(String holder, LocalDateTime now, Duration timeout) {
        requireNonNull(timeout, "Lock timeout");
        if (timeout.isNegative() || timeout.isZero()) {
            throw new InvalidRequestException("Lock timeout must be positive");
        }
        this.lockedBy = requireText(holder, "Locked by");
        this.acquiredAt = requireNonNull(now, "Current time");
        this.expiresAt = now.plus(timeout);
    }

    public Long getId() {
        return id;
    }

    public String getRecordType() {
        return recordType;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getLockedBy() {
        return lockedBy;
    }

    public LocalDateTime getAcquiredAt() {
        return acquiredAt;
    }

    public LocalDateTime getExpiresAt() {
        return expiresAt;
    }
}

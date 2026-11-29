package com.carworkshop.exception;

import java.time.LocalDateTime;

/** Another user holds the edit lock on a repair order (step B5). */
public class RecordLockedException extends ConflictException {

    private final String recordId;
    private final String lockedBy;
    private final LocalDateTime lockExpiresAt;

    public RecordLockedException(String recordId, String lockedBy, LocalDateTime lockExpiresAt) {
        super("Record " + recordId + " is currently being edited by " + lockedBy
                + ". Please wait until it becomes available (lock expires at " + lockExpiresAt + ").");
        this.recordId = recordId;
        this.lockedBy = lockedBy;
        this.lockExpiresAt = lockExpiresAt;
    }

    public String getRecordId() {
        return recordId;
    }

    public String getLockedBy() {
        return lockedBy;
    }

    public LocalDateTime getLockExpiresAt() {
        return lockExpiresAt;
    }
}

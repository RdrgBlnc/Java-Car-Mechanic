package com.carworkshop.service;

import com.carworkshop.exception.RecordLockedException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.RecordLock;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.RecordLockRepository;
import com.carworkshop.security.AccessPolicy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Optional;

/**
 * F8 record locking (pessimistic, with a timeout).
 *
 * <ul>
 *   <li>Whoever edits a record holds its lock for 15 minutes; every new edit renews it.</li>
 *   <li>While the lock is active, everyone else has read-only access: their edits get a 409
 *       ({@link RecordLockedException}) saying who holds the lock and until when.</li>
 *   <li>The holder releases the lock when done; ADMIN can force-release anyone's lock (audited).</li>
 *   <li>An expired lock is ignored and taken over by the next editor; expired rows are also
 *       deleted every few minutes.</li>
 * </ul>
 *
 * All methods join the caller's transaction, so taking the lock and the edit itself are saved
 * (or rolled back) together. The unique constraint on (recordType, recordId) and {@code @Version}
 * on RecordLock protect against two users locking the same record at the same moment.
 */
@Service
@Transactional
public class RecordLockService {

    private static final Logger log = LoggerFactory.getLogger(RecordLockService.class);
    static final String AUDIT_ENTITY = "RecordLock";

    private final RecordLockRepository lockRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;
    private final Clock clock;
    private final Duration timeout;

    public RecordLockService(RecordLockRepository lockRepository, AccessPolicy accessPolicy,
                             AuditService auditService, Clock clock,
                             @Value("${workshop.lock.timeout:15m}") Duration timeout) {
        if (timeout == null || timeout.isNegative() || timeout.isZero()) {
            throw new IllegalArgumentException("workshop.lock.timeout must be positive");
        }
        this.lockRepository = lockRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
        this.clock = clock;
        this.timeout = timeout;
    }

    /** What a user sees about a record's lock. readOnly = someone else is editing it right now. */
    public record LockStatus(String recordType, String recordId, boolean locked, String lockedBy,
                             LocalDateTime acquiredAt, LocalDateTime expiresAt,
                             boolean heldByYou, boolean readOnly) {

        static LockStatus free(String recordType, String recordId) {
            return new LockStatus(recordType, recordId, false, null, null, null, false, false);
        }

        static LockStatus of(RecordLock lock, String username) {
            boolean mine = lock.isHeldBy(username);
            return new LockStatus(lock.getRecordType(), lock.getRecordId(), true, lock.getLockedBy(),
                    lock.getAcquiredAt(), lock.getExpiresAt(), mine, !mine);
        }
    }

    // ---------- Used by the lock endpoints ----------

    @Transactional(readOnly = true)
    public LockStatus getStatus(String recordType, String recordId) {
        String username = accessPolicy.currentUsername();
        return findActive(recordType, recordId)
                .map(lock -> LockStatus.of(lock, username))
                .orElse(LockStatus.free(recordType, recordId));
    }

    /** "I am going to edit this": takes or renews the lock for the current user. */
    public LockStatus acquire(String recordType, String recordId) {
        AppUser user = accessPolicy.requireCurrentUser();
        return LockStatus.of(acquireFor(recordType, recordId, user.getUsername()), user.getUsername());
    }

    /**
     * "I am done": releases the current user's lock. Releasing a record that is not locked does nothing.
     * Only ADMIN can release a lock held by somebody else.
     */
    public void release(String recordType, String recordId) {
        AppUser user = accessPolicy.requireCurrentUser();
        Optional<RecordLock> existing = lockRepository.findByRecordTypeAndRecordId(recordType, recordId);
        if (existing.isEmpty()) {
            return;
        }
        RecordLock lock = existing.get();
        LocalDateTime now = now();
        if (!lock.isExpired(now) && !lock.isHeldBy(user.getUsername())) {
            if (!user.hasRole(UserRole.ADMIN)) {
                throw new UnauthorizedActionException("Only " + lock.getLockedBy()
                        + " or an administrator can release the lock on " + recordId);
            }
            auditService.record(AUDIT_ENTITY, recordType + ":" + recordId, AuditAction.DELETED, "lockedBy",
                    lock.getLockedBy(), null, user.getUsername());
            log.info("Lock on {} {} held by {} force-released by {}", recordType, recordId,
                    lock.getLockedBy(), user.getUsername());
        }
        lockRepository.delete(lock);
    }

    // ---------- Used by other services before an edit ----------

    /**
     * Takes or renews the lock for {@code username}. Throws {@link RecordLockedException} (409)
     * when another user holds an active lock on the record.
     */
    public RecordLock acquireFor(String recordType, String recordId, String username) {
        LocalDateTime now = now();
        Optional<RecordLock> existing = lockRepository.findByRecordTypeAndRecordId(recordType, recordId);
        if (existing.isEmpty()) {
            return createLock(recordType, recordId, username, now);
        }
        RecordLock lock = existing.get();
        if (lock.isHeldBy(username)) {
            lock.renew(now, timeout);
            return lock;
        }
        if (!lock.isExpired(now)) {
            throw new RecordLockedException(recordId, lock.getLockedBy(), lock.getExpiresAt());
        }
        log.info("Expired lock on {} {} (held by {}) taken over by {}", recordType, recordId,
                lock.getLockedBy(), username);
        lock.takeOver(username, now, timeout);
        return lock;
    }

    /**
     * For edits that do not need exclusive access (e.g. adding a work log): allowed unless
     * another user is editing the record right now. Does not take the lock.
     */
    @Transactional(readOnly = true)
    public void requireNotLockedByOthers(String recordType, String recordId, String username) {
        findActive(recordType, recordId)
                .filter(lock -> !lock.isHeldBy(username))
                .ifPresent(lock -> {
                    throw new RecordLockedException(recordId, lock.getLockedBy(), lock.getExpiresAt());
                });
    }

    /** Deletes expired locks every 5 minutes. Expired locks are already ignored, this only tidies up. */
    @Scheduled(fixedDelayString = "${workshop.lock.cleanup-interval:5m}")
    public int releaseExpiredLocks() {
        int deleted = lockRepository.deleteExpired(now());
        if (deleted > 0) {
            log.info("Removed {} expired record lock(s)", deleted);
        }
        return deleted;
    }

    public Duration getTimeout() {
        return timeout;
    }

    private RecordLock createLock(String recordType, String recordId, String username, LocalDateTime now) {
        try {
            return lockRepository.saveAndFlush(new RecordLock(recordType, recordId, username, now, timeout));
        } catch (DataIntegrityViolationException raceLost) {
            // Another user created the lock between our check and our insert.
            throw new RecordLockedException(recordId, "another user", now.plus(timeout));
        }
    }

    private Optional<RecordLock> findActive(String recordType, String recordId) {
        LocalDateTime now = now();
        return lockRepository.findByRecordTypeAndRecordId(recordType, recordId)
                .filter(lock -> !lock.isExpired(now));
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

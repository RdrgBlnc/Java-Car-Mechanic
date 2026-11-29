package com.carworkshop.service;

import com.carworkshop.exception.RecordLockedException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.RecordLock;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.RecordLockRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.testdata.MutableClock;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.dao.DataIntegrityViolationException;

import java.time.Duration;
import java.util.Optional;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F8 locking: locked / renewed / expired / released, read-only for others, admin force-release.
 * The repository is a small in-memory stand-in (one lock row at most), the clock can be moved forward.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RecordLockServiceTest {

    private static final String TYPE = "RepairOrder";
    private static final String ID = "RO-1001";

    @Mock RecordLockRepository lockRepository;
    @Mock AccessPolicy accessPolicy;
    @Mock AuditService auditService;

    private MutableClock clock;
    private RecordLockService service;
    /** The single lock row "in the database" for RO-1001. */
    private RecordLock stored;

    @BeforeEach
    void setUp() {
        clock = MutableClock.atNow();
        service = new RecordLockService(lockRepository, accessPolicy, auditService, clock, Duration.ofMinutes(15));
        when(lockRepository.findByRecordTypeAndRecordId(TYPE, ID)).thenAnswer(inv -> Optional.ofNullable(stored));
        when(lockRepository.saveAndFlush(any())).thenAnswer(inv -> stored = inv.getArgument(0));
        doAnswer(inv -> stored = null).when(lockRepository).delete(any());
    }

    private AppUser actAs(String username, UserRole role) {
        AppUser user = TestData.user(username, role);
        when(accessPolicy.currentUsername()).thenReturn(username);
        when(accessPolicy.requireCurrentUser()).thenReturn(user);
        return user;
    }

    @Test
    void firstEditorGetsAFifteenMinuteLock() {
        RecordLock lock = service.acquireFor(TYPE, ID, "reception1");

        assertThat(lock.getLockedBy()).isEqualTo("reception1");
        assertThat(lock.getExpiresAt()).isEqualTo(NOW.plusMinutes(15));
    }

    @Test
    void anotherUserIsBlockedWhileTheLockIsActive() {
        service.acquireFor(TYPE, ID, "reception1");
        clock.advance(Duration.ofMinutes(10));

        assertThatThrownBy(() -> service.acquireFor(TYPE, ID, "reception2"))
                .isInstanceOf(RecordLockedException.class)
                .hasMessageContaining("reception1")
                .satisfies(ex -> assertThat(((RecordLockedException) ex).getLockExpiresAt())
                        .isEqualTo(NOW.plusMinutes(15)));
    }

    @Test
    void eachEditByTheHolderRenewsTheLock() {
        service.acquireFor(TYPE, ID, "reception1");
        clock.advance(Duration.ofMinutes(10));

        RecordLock renewed = service.acquireFor(TYPE, ID, "reception1");

        assertThat(renewed.getExpiresAt()).isEqualTo(NOW.plusMinutes(25));
    }

    @Test
    void expiredLockIsTakenOverByTheNextEditor() {
        service.acquireFor(TYPE, ID, "reception1");
        clock.advance(Duration.ofMinutes(15));

        RecordLock lock = service.acquireFor(TYPE, ID, "reception2");

        assertThat(lock.getLockedBy()).isEqualTo("reception2");
        assertThat(lock.getExpiresAt()).isEqualTo(NOW.plusMinutes(30));
    }

    @Test
    void releasedLockLetsAnotherUserEdit() {
        actAs("reception1", UserRole.RECEPTIONIST);
        service.acquire(TYPE, ID);

        service.release(TYPE, ID);

        assertThat(stored).isNull();
        assertThat(service.acquireFor(TYPE, ID, "reception2").getLockedBy()).isEqualTo("reception2");
    }

    @Test
    void othersSeeTheRecordAsReadOnly() {
        service.acquireFor(TYPE, ID, "reception1");

        actAs("reception2", UserRole.RECEPTIONIST);
        RecordLockService.LockStatus status = service.getStatus(TYPE, ID);
        assertThat(status.locked()).isTrue();
        assertThat(status.readOnly()).isTrue();
        assertThat(status.lockedBy()).isEqualTo("reception1");

        actAs("reception1", UserRole.RECEPTIONIST);
        assertThat(service.getStatus(TYPE, ID).heldByYou()).isTrue();
        assertThat(service.getStatus(TYPE, ID).readOnly()).isFalse();
    }

    @Test
    void expiredLockIsReportedAsFree() {
        service.acquireFor(TYPE, ID, "reception1");
        clock.advance(Duration.ofMinutes(16));
        actAs("reception2", UserRole.RECEPTIONIST);

        assertThat(service.getStatus(TYPE, ID).locked()).isFalse();
        assertThatCode(() -> service.requireNotLockedByOthers(TYPE, ID, "reception2")).doesNotThrowAnyException();
    }

    @Test
    void appendOnlyEditsAreBlockedOnlyByOtherUsersLocks() {
        service.acquireFor(TYPE, ID, "engine1");

        assertThatCode(() -> service.requireNotLockedByOthers(TYPE, ID, "engine1")).doesNotThrowAnyException();
        assertThatThrownBy(() -> service.requireNotLockedByOthers(TYPE, ID, "engine2"))
                .isInstanceOf(RecordLockedException.class);
    }

    @Test
    void onlyTheHolderOrAnAdminCanReleaseAnActiveLock() {
        service.acquireFor(TYPE, ID, "reception1");

        actAs("reception2", UserRole.RECEPTIONIST);
        assertThatThrownBy(() -> service.release(TYPE, ID))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(stored).isNotNull();

        actAs("admin1", UserRole.ADMIN);
        service.release(TYPE, ID);
        assertThat(stored).isNull();
        verify(auditService).record(eq("RecordLock"), eq("RepairOrder:RO-1001"), eq(AuditAction.DELETED),
                eq("lockedBy"), eq("reception1"), eq(null), eq("admin1"));
    }

    @Test
    void releasingAnUnlockedRecordDoesNothing() {
        actAs("reception1", UserRole.RECEPTIONIST);

        assertThatCode(() -> service.release(TYPE, ID)).doesNotThrowAnyException();
        verify(lockRepository, never()).delete(any());
    }

    @Test
    void twoUsersLockingAtTheSameMomentGetA409NotA500() {
        when(lockRepository.saveAndFlush(any())).thenThrow(new DataIntegrityViolationException("uk_record_lock"));

        assertThatThrownBy(() -> service.acquireFor(TYPE, ID, "reception2"))
                .isInstanceOf(RecordLockedException.class);
    }

    @Test
    void cleanUpDeletesExpiredLocks() {
        when(lockRepository.deleteExpired(NOW)).thenReturn(2);

        assertThat(service.releaseExpiredLocks()).isEqualTo(2);
    }
}

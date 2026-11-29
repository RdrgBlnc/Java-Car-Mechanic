package com.carworkshop.model;

import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.Test;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;

class RecordLockTest {

    @Test
    void lockLastsFifteenMinutes() {
        RecordLock lock = TestData.lock("RO-1001", "mechanic1", NOW);

        assertThat(lock.getExpiresAt()).isEqualTo(NOW.plusMinutes(15));
        assertThat(lock.isExpired(NOW.plusMinutes(14).plusSeconds(59))).isFalse();
        assertThat(lock.isExpired(NOW.plusMinutes(15))).isTrue();
    }

    @Test
    void activeLockBlocksOthersButNotTheHolder() {
        RecordLock lock = TestData.lock("RO-1001", "mechanic1", NOW);

        assertThat(lock.blocks("mechanic1", NOW.plusMinutes(5))).isFalse();
        assertThat(lock.blocks("MECHANIC1", NOW.plusMinutes(5))).isFalse();
        assertThat(lock.blocks("mechanic2", NOW.plusMinutes(5))).isTrue();
        assertThat(lock.blocks("mechanic2", NOW.plusMinutes(15))).isFalse();
    }

    @Test
    void renewAndTakeOverRestartTheTimeout() {
        RecordLock lock = TestData.lock("RO-1001", "mechanic1", NOW);

        lock.renew(NOW.plusMinutes(10), RecordLock.DEFAULT_TIMEOUT);
        assertThat(lock.getExpiresAt()).isEqualTo(NOW.plusMinutes(25));

        lock.takeOver("mechanic2", NOW.plusMinutes(30), RecordLock.DEFAULT_TIMEOUT);
        assertThat(lock.getLockedBy()).isEqualTo("mechanic2");
        assertThat(lock.getAcquiredAt()).isEqualTo(NOW.plusMinutes(30));
        assertThat(lock.getExpiresAt()).isEqualTo(NOW.plusMinutes(45));
    }
}

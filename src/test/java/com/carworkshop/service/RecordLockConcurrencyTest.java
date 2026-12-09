package com.carworkshop.service;

import com.carworkshop.exception.RecordLockedException;
import com.carworkshop.model.RecordLock;
import com.carworkshop.repository.RecordLockRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * F8 under pressure: several users try to lock the same repair order at exactly the same moment,
 * each in their own thread and transaction, against a real database. Exactly one of them must get
 * the lock; every other user must get a RecordLockedException (409), never a 500.
 * The unit test in RecordLockServiceTest only simulates the race with a mock; this one runs it.
 */
@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:lock-race-test;DB_CLOSE_DELAY=-1",
        "workshop.demo-data=false"
})
@DirtiesContext
class RecordLockConcurrencyTest {

    private static final int USERS = 8;
    private static final String TYPE = "RepairOrder";
    private static final String ID = "RO-9999";

    @Autowired
    RecordLockService lockService;

    @Autowired
    RecordLockRepository lockRepository;

    @Test
    void usersLockingTheSameRecordAtTheSameMoment_onlyOneGetsTheLock() throws Exception {
        List<Future<String>> results = new ArrayList<>();
        List<String> winners = new ArrayList<>();
        // try-with-resources: close() waits until every thread has finished
        try (ExecutorService pool = Executors.newFixedThreadPool(USERS)) {
            // Arrange: every thread waits at the start line until all of them are ready
            CountDownLatch ready = new CountDownLatch(USERS);
            CountDownLatch start = new CountDownLatch(1);
            for (int i = 1; i <= USERS; i++) {
                String username = "user" + i;
                results.add(pool.submit(() -> {
                    ready.countDown();
                    start.await();
                    try {
                        lockService.acquireFor(TYPE, ID, username);
                        return username;
                    } catch (RecordLockedException lockedByAnotherUser) {
                        return null;
                    }
                }));
            }
            boolean allReady = ready.await(10, TimeUnit.SECONDS);

            // Act: all users try to lock at once (always released, so no thread is left waiting)
            start.countDown();
            assertThat(allReady).isTrue();

            // Assert: any other exception (a 500 for the user) makes get() throw and the test fail
            for (Future<String> result : results) {
                String winner = result.get(30, TimeUnit.SECONDS);
                if (winner != null) {
                    winners.add(winner);
                }
            }
        }
        assertThat(winners).hasSize(1);
        RecordLock lock = lockRepository.findByRecordTypeAndRecordId(TYPE, ID).orElseThrow();
        assertThat(lock.getLockedBy()).isEqualTo(winners.getFirst());
    }
}

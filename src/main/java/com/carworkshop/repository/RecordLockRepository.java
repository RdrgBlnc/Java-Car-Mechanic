package com.carworkshop.repository;

import com.carworkshop.model.RecordLock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface RecordLockRepository extends JpaRepository<RecordLock, Long> {

    Optional<RecordLock> findByRecordTypeAndRecordId(String recordType, String recordId);

    List<RecordLock> findByLockedByIgnoreCase(String username);

    /** Clean-up of expired locks. Returns how many rows were removed. */
    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("delete from RecordLock l where l.expiresAt <= :now")
    int deleteExpired(@Param("now") LocalDateTime now);
}

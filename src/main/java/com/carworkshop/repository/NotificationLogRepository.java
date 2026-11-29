package com.carworkshop.repository;

import com.carworkshop.model.NotificationLog;
import com.carworkshop.model.enums.NotificationType;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, Long> {

    boolean existsByTypeAndReferenceCode(NotificationType type, String referenceCode);

    /** "RO-1001" finds the car-ready notice; "APT-1001" finds all reminders of that appointment. */
    List<NotificationLog> findByReferenceCodeStartingWithOrderBySentAtDesc(String referenceCodePrefix);

    List<NotificationLog> findByTypeOrderBySentAtDesc(NotificationType type);

    List<NotificationLog> findAllByOrderBySentAtDesc();
}

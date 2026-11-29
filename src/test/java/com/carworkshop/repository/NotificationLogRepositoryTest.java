package com.carworkshop.repository;

import com.carworkshop.model.enums.NotificationType;
import com.carworkshop.service.notification.DbLogSender;
import com.carworkshop.service.notification.Notification;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.dao.DataIntegrityViolationException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** DbLogSender against the real H2 table: rows are stored and the same notice cannot be stored twice. */
@DataJpaTest
class NotificationLogRepositoryTest {

    @Autowired
    private NotificationLogRepository repository;

    private DbLogSender sender;

    @BeforeEach
    void setUp() {
        sender = new DbLogSender(repository, TestData.fixedClock());
    }

    private static Notification notice(NotificationType type, String reference) {
        return new Notification(type, reference, "John Smith", "john@example.com", "Subject", "Message");
    }

    @Test
    void storesTheNotificationAndFindsItByReference() {
        sender.send(notice(NotificationType.APPOINTMENT_REMINDER, "APT-1001@2026-12-02T10:00"));
        sender.send(notice(NotificationType.CAR_READY, "RO-1001"));

        assertThat(repository.existsByTypeAndReferenceCode(NotificationType.CAR_READY, "RO-1001")).isTrue();
        assertThat(repository.findByReferenceCodeStartingWithOrderBySentAtDesc("APT-1001")).hasSize(1);
        assertThat(repository.findByTypeOrderBySentAtDesc(NotificationType.CAR_READY).get(0).getSentAt())
                .isEqualTo(TestData.NOW);
    }

    @Test
    void theSameNoticeCannotBeStoredTwice() {
        sender.send(notice(NotificationType.CAR_READY, "RO-1001"));

        assertThatThrownBy(() -> sender.send(notice(NotificationType.CAR_READY, "RO-1001")))
                .isInstanceOf(DataIntegrityViolationException.class);
    }
}

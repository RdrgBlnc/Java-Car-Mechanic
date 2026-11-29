package com.carworkshop.service.notification;

import com.carworkshop.model.NotificationLog;
import com.carworkshop.repository.NotificationLogRepository;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.LocalDateTime;

/**
 * Stores every notification in the notification_log table. Runs first (@Order(1)):
 * its rows are also how NotificationService knows a notification was already sent.
 */
@Component
@Order(1)
public class DbLogSender implements NotificationSender {

    private final NotificationLogRepository repository;
    private final Clock clock;

    public DbLogSender(NotificationLogRepository repository, Clock clock) {
        this.repository = repository;
        this.clock = clock;
    }

    @Override
    public String channel() {
        return "DB";
    }

    @Override
    public void send(Notification notification) {
        repository.saveAndFlush(new NotificationLog(notification.type(), notification.referenceCode(),
                notification.recipientName(), notification.contact(), notification.subject(),
                notification.message(), LocalDateTime.now(clock)));
    }
}

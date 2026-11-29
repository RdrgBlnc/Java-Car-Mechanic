package com.carworkshop.service.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** Stands in for e-mail/SMS: writes the message to the application log. */
@Component
@Order(2)
public class ConsoleSender implements NotificationSender {

    private static final Logger log = LoggerFactory.getLogger(ConsoleSender.class);

    @Override
    public String channel() {
        return "CONSOLE";
    }

    @Override
    public void send(Notification notification) {
        log.info("[{}] To: {} <{}> | {} | {}", notification.type(), notification.recipientName(),
                notification.contact(), notification.subject(), notification.message());
    }
}

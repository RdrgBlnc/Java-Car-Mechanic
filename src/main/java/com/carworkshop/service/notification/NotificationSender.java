package com.carworkshop.service.notification;

/**
 * One way of delivering a notification (console, database log, and later e-mail or SMS).
 * Every Spring bean implementing this interface is used by NotificationService,
 * so adding a channel = adding one class.
 */
public interface NotificationSender {

    /** Short name for logs, e.g. "CONSOLE". */
    String channel();

    /** Delivers the notification. May throw: NotificationService logs the error and goes on with the other senders. */
    void send(Notification notification);
}

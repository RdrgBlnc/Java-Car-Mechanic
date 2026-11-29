package com.carworkshop.service.notification;

import com.carworkshop.repository.NotificationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Sends one notification through every {@link NotificationSender}, at most once.
 *
 * <ul>
 *   <li>Duplicates: if notification_log already has the same (type, referenceCode), nothing is sent.
 *       The unique constraint on that table is the final guarantee.</li>
 *   <li>Order: DbLogSender first, then the others. Once the log row exists the notification counts as sent,
 *       so a later run never sends it again (at most once, rather than spamming the customer).</li>
 *   <li>Failures: a sender that throws is logged and skipped; the other senders still run.</li>
 *   <li>Own transaction (REQUIRES_NEW): a notification problem can never roll back the caller's work,
 *       e.g. completing a repair order.</li>
 * </ul>
 */
@Service
public class NotificationDispatcher {

    private static final Logger log = LoggerFactory.getLogger(NotificationDispatcher.class);

    private final List<NotificationSender> senders;
    private final NotificationLogRepository notificationLogRepository;

    /** Spring injects every NotificationSender bean, sorted by @Order. */
    public NotificationDispatcher(List<NotificationSender> senders, NotificationLogRepository notificationLogRepository) {
        this.senders = List.copyOf(senders);
        this.notificationLogRepository = notificationLogRepository;
    }

    /** @return true if it was sent now, false if it had already been sent before. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public boolean dispatch(Notification notification) {
        if (alreadySent(notification)) {
            log.debug("{} for {} already sent, skipping", notification.type(), notification.referenceCode());
            return false;
        }
        for (NotificationSender sender : senders) {
            try {
                sender.send(notification);
            } catch (RuntimeException ex) {
                log.error("Sending {} for {} through {} failed: {}", notification.type(),
                        notification.referenceCode(), sender.channel(), ex.getMessage());
            }
        }
        return true;
    }

    @Transactional(readOnly = true)
    public boolean alreadySent(Notification notification) {
        return notificationLogRepository.existsByTypeAndReferenceCode(notification.type(), notification.referenceCode());
    }

    public List<String> channels() {
        return senders.stream().map(NotificationSender::channel).toList();
    }
}

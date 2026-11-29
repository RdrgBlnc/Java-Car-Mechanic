package com.carworkshop.dto.response;

import com.carworkshop.model.NotificationLog;
import com.carworkshop.model.enums.NotificationType;

import java.time.LocalDateTime;

public record NotificationResponse(
        Long id,
        NotificationType type,
        String referenceCode,
        String recipientName,
        String contact,
        String subject,
        String message,
        LocalDateTime sentAt
) {

    public static NotificationResponse from(NotificationLog log) {
        return new NotificationResponse(log.getId(), log.getType(), log.getReferenceCode(),
                log.getRecipientName(), log.getContact(), log.getSubject(), log.getMessage(), log.getSentAt());
    }
}

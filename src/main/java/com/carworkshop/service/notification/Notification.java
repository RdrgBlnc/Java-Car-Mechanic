package com.carworkshop.service.notification;

import com.carworkshop.model.enums.NotificationType;

import java.util.Objects;

/**
 * A message to a customer, independent of how it is delivered.
 *
 * @param referenceCode what it is about, used to avoid duplicates: e.g. "RO-1001", or
 *                      "APT-1001@2026-12-02T10:00" for reminders (a rescheduled appointment gets a new reminder)
 * @param contact       email, or phone when the customer has no email
 */
public record Notification(NotificationType type, String referenceCode, String recipientName,
                           String contact, String subject, String message) {

    public Notification {
        Objects.requireNonNull(type, "type");
        Objects.requireNonNull(referenceCode, "referenceCode");
        Objects.requireNonNull(message, "message");
    }
}

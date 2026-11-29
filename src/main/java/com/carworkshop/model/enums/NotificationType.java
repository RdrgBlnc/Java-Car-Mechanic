package com.carworkshop.model.enums;

/** What a notification is about (F4). */
public enum NotificationType {
    /** Sent before a pending/confirmed appointment. */
    APPOINTMENT_REMINDER,
    /** Sent when a repair order is COMPLETED: the customer can pick the car up. */
    CAR_READY
}

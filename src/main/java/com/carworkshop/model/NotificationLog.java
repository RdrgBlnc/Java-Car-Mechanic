package com.carworkshop.model;

import com.carworkshop.model.enums.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * A notification that was sent (F4). The unique (type, referenceCode) pair guarantees
 * the same reminder or "car ready" notice is never stored, and so never sent, twice.
 */
@Entity
@Table(name = "notification_log",
        uniqueConstraints = @UniqueConstraint(name = "uk_notification_type_reference",
                columnNames = {"notification_type", "reference_code"}))
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(name = "notification_type", nullable = false, length = 30)
    private NotificationType type;

    @Column(name = "reference_code", nullable = false, length = 60)
    private String referenceCode;

    @Column(length = 130)
    private String recipientName;

    @Column(length = 130)
    private String contact;

    @Column(length = 150)
    private String subject;

    @Column(nullable = false, length = 1000)
    private String message;

    @Column(nullable = false)
    private LocalDateTime sentAt;

    /** Required by JPA only. */
    protected NotificationLog() {
    }

    public NotificationLog(NotificationType type, String referenceCode, String recipientName, String contact,
                           String subject, String message, LocalDateTime sentAt) {
        this.type = requireNonNull(type, "Notification type");
        this.referenceCode = requireText(referenceCode, "Reference code");
        this.recipientName = optionalText(recipientName);
        this.contact = optionalText(contact);
        this.subject = optionalText(subject);
        this.message = requireText(message, "Message");
        this.sentAt = requireNonNull(sentAt, "Sent at");
    }

    public Long getId() {
        return id;
    }

    public NotificationType getType() {
        return type;
    }

    public String getReferenceCode() {
        return referenceCode;
    }

    public String getRecipientName() {
        return recipientName;
    }

    public String getContact() {
        return contact;
    }

    public String getSubject() {
        return subject;
    }

    public String getMessage() {
        return message;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }
}

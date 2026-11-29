package com.carworkshop.controller;

import com.carworkshop.dto.response.NotificationResponse;
import com.carworkshop.model.enums.NotificationType;
import com.carworkshop.service.notification.NotificationService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/** F4: notification history, and a manual trigger for the appointment reminders. */
@RestController
@RequestMapping("/api/notifications")
public class NotificationController {

    private final NotificationService notificationService;

    public NotificationController(NotificationService notificationService) {
        this.notificationService = notificationService;
    }

    /** GET /api/notifications?reference=RO-1001 | ?reference=APT-1001 | ?type=CAR_READY */
    @GetMapping
    public List<NotificationResponse> history(@RequestParam(required = false) String reference,
                                              @RequestParam(required = false) NotificationType type) {
        return notificationService.history(reference, type).stream().map(NotificationResponse::from).toList();
    }

    /** Sends the reminders now instead of waiting for the next scheduled run. */
    @PostMapping("/appointment-reminders")
    public Map<String, Integer> sendRemindersNow() {
        return Map.of("sent", notificationService.sendAppointmentRemindersNow());
    }
}

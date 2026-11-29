package com.carworkshop.service.notification;

import com.carworkshop.model.Appointment;
import com.carworkshop.model.Customer;
import com.carworkshop.model.NotificationLog;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.NotificationType;
import com.carworkshop.repository.NotificationLogRepository;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.service.AppointmentService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * F4 reminders and notices.
 * <ul>
 *   <li>Appointment reminder: every 15 minutes, every PENDING/CONFIRMED appointment starting in the
 *       next 24 hours gets one reminder. Rescheduling gives the appointment a new reminder.</li>
 *   <li>"Car ready": sent when a repair order becomes COMPLETED.</li>
 * </ul>
 * Delivery and duplicate protection are done by {@link NotificationDispatcher}. Failures are logged
 * and never stop the caller.
 */
@Service
@Transactional(readOnly = true)
public class NotificationService {

    private static final Logger log = LoggerFactory.getLogger(NotificationService.class);
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy 'at' HH:mm");

    private final NotificationDispatcher dispatcher;
    private final AppointmentService appointmentService;
    private final NotificationLogRepository notificationLogRepository;
    private final AccessPolicy accessPolicy;
    private final Clock clock;
    private final Duration reminderWindow;

    public NotificationService(NotificationDispatcher dispatcher, AppointmentService appointmentService,
                               NotificationLogRepository notificationLogRepository, AccessPolicy accessPolicy,
                               Clock clock,
                               @Value("${workshop.reminders.before-appointment:24h}") Duration reminderWindow) {
        this.dispatcher = dispatcher;
        this.appointmentService = appointmentService;
        this.notificationLogRepository = notificationLogRepository;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
        this.reminderWindow = reminderWindow;
    }

    // ---------- Appointment reminders ----------

    /** Runs on a schedule. Returns how many reminders were sent now (already-sent ones are not counted). */
    @Scheduled(fixedDelayString = "${workshop.reminders.interval:15m}",
            initialDelayString = "${workshop.reminders.initial-delay:1m}")
    public int sendAppointmentReminders() {
        LocalDateTime now = LocalDateTime.now(clock);
        List<Appointment> upcoming = appointmentService.getUpcomingActiveAppointments(now, now.plus(reminderWindow));
        int sent = 0;
        for (Appointment appointment : upcoming) {
            if (safeDispatch(appointmentReminder(appointment))) {
                sent++;
            }
        }
        if (sent > 0) {
            log.info("Sent {} appointment reminder(s)", sent);
        }
        return sent;
    }

    /** Same as the scheduled run, started by a user from the API (reception or admin). */
    public int sendAppointmentRemindersNow() {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        return sendAppointmentReminders();
    }

    // ---------- Car ready ----------

    /** Called by RepairOrderService when an order becomes COMPLETED (inside its transaction). Never throws. */
    @Transactional
    public boolean notifyCarReady(RepairOrder order) {
        return safeDispatch(carReady(order));
    }

    // ---------- History ----------

    /** Filters are optional: reference prefix (RO-1001, APT-1001) first, then type. */
    public List<NotificationLog> history(String reference, NotificationType type) {
        if (reference != null && !reference.isBlank()) {
            return notificationLogRepository.findByReferenceCodeStartingWithOrderBySentAtDesc(reference.trim());
        }
        if (type != null) {
            return notificationLogRepository.findByTypeOrderBySentAtDesc(type);
        }
        return notificationLogRepository.findAllByOrderBySentAtDesc();
    }

    // ---------- Messages ----------

    static Notification appointmentReminder(Appointment appointment) {
        Customer customer = appointment.getCustomer();
        Vehicle vehicle = appointment.getVehicle();
        String reference = appointment.getCode() + "@" + appointment.getStartTime();
        String message = "Hello " + customer.getFullName() + ", this is a reminder of your "
                + appointment.getType().name().toLowerCase().replace('_', ' ') + " appointment on "
                + appointment.getStartTime().format(DATE_TIME) + " for your " + vehicle.getDescription()
                + ". Reference " + appointment.getCode() + ".";
        return new Notification(NotificationType.APPOINTMENT_REMINDER, reference, customer.getFullName(),
                contactOf(customer), "Appointment reminder " + appointment.getCode(), message);
    }

    static Notification carReady(RepairOrder order) {
        Customer customer = order.getCustomer();
        String message = "Hello " + customer.getFullName() + ", your " + order.getVehicle().getDescription()
                + " is ready for pickup. Repair order " + order.getCode() + ".";
        return new Notification(NotificationType.CAR_READY, order.getCode(), customer.getFullName(),
                contactOf(customer), "Your car is ready (" + order.getCode() + ")", message);
    }

    private static String contactOf(Customer customer) {
        return customer.getEmail() != null && !customer.getEmail().isBlank() ? customer.getEmail() : customer.getPhone();
    }

    private boolean safeDispatch(Notification notification) {
        try {
            return dispatcher.dispatch(notification);
        } catch (RuntimeException ex) {
            log.error("Could not send {} for {}: {}", notification.type(), notification.referenceCode(),
                    ex.getMessage());
            return false;
        }
    }
}

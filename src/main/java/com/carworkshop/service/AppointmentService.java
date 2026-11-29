package com.carworkshop.service;

import com.carworkshop.dto.request.AppointmentRequest;
import com.carworkshop.dto.request.RescheduleRequest;
import com.carworkshop.exception.AppointmentConflictException;
import com.carworkshop.exception.AppointmentNotFoundException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.AppointmentStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppointmentRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;

/**
 * F3: create, reschedule, confirm, cancel, complete appointments.
 * Main rule: a mechanic cannot have two appointments at the same time.
 * Reading is open to everybody. Changes: RECEPTIONIST or ADMIN; a MECHANIC may also mark one completed.
 */
@Service
@Transactional
public class AppointmentService {

    static final String ENTITY_TYPE = "Appointment";

    /** Statuses that occupy the mechanic's time (PENDING, CONFIRMED). */
    static final List<AppointmentStatus> ACTIVE_STATUSES = Arrays.stream(AppointmentStatus.values())
            .filter(AppointmentStatus::blocksTimeSlot)
            .toList();

    private final AppointmentRepository appointmentRepository;
    private final CustomerService customerService;
    private final VehicleService vehicleService;
    private final MechanicService mechanicService;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public AppointmentService(AppointmentRepository appointmentRepository, CustomerService customerService,
                              VehicleService vehicleService, MechanicService mechanicService,
                              AuditService auditService, AccessPolicy accessPolicy, Clock clock) {
        this.appointmentRepository = appointmentRepository;
        this.customerService = customerService;
        this.vehicleService = vehicleService;
        this.mechanicService = mechanicService;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    public Appointment bookAppointment(AppointmentRequest request, String performedBy) {
        requireFrontDesk();
        Customer customer = customerService.getCustomer(request.customerCode());
        Vehicle vehicle = vehicleService.getVehicle(request.vehicleCode());
        Mechanic mechanic = mechanicService.getMechanic(request.mechanicCode());
        if (!mechanic.isActive()) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode() + " is not active");
        }
        requireFuture(request.startTime());

        // The constructor checks that the vehicle belongs to the customer and the duration is valid
        Appointment appointment = new Appointment(customer, vehicle, mechanic, request.startTime(),
                request.durationMinutes(), request.type(), request.notes());
        ensureNoConflict(mechanic, appointment.getStartTime(), appointment.getEndTime(), null);

        Appointment saved = appointmentRepository.save(appointment);
        saved.assignCode(BusinessCode.APPOINTMENT.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), performedBy);
        return saved;
    }

    public Appointment reschedule(String code, RescheduleRequest request, String performedBy) {
        requireFrontDesk();
        Appointment appointment = getAppointment(code);
        if (!appointment.canBeRescheduled()) {
            throw new InvalidStatusTransitionException("Appointment " + code + " is "
                    + appointment.getStatus() + " and can no longer be rescheduled");
        }
        int duration = Appointment.validateDuration(request.durationMinutes());
        requireFuture(request.startTime());

        LocalDateTime newStart = request.startTime();
        LocalDateTime newEnd = newStart.plusMinutes(duration);
        ensureNoConflict(appointment.getMechanic(), newStart, newEnd, appointment.getId());

        LocalDateTime oldStart = appointment.getStartTime();
        appointment.reschedule(newStart, duration);
        auditService.recordFieldChange(ENTITY_TYPE, code, "startTime", oldStart, newStart, performedBy);
        return appointment;
    }

    public Appointment confirm(String code, String performedBy) {
        requireFrontDesk();
        return changeStatus(code, AppointmentStatus.CONFIRMED, performedBy);
    }

    public Appointment cancel(String code, String performedBy) {
        requireFrontDesk();
        return changeStatus(code, AppointmentStatus.CANCELLED, performedBy);
    }

    public Appointment complete(String code, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN, UserRole.MECHANIC);
        return changeStatus(code, AppointmentStatus.COMPLETED, performedBy);
    }

    public Appointment markMissed(String code, String performedBy) {
        requireFrontDesk();
        return changeStatus(code, AppointmentStatus.MISSED, performedBy);
    }

    @Transactional(readOnly = true)
    public Appointment getAppointment(String code) {
        return appointmentRepository.findByCode(code)
                .orElseThrow(() -> new AppointmentNotFoundException(code));
    }

    /** One day's appointments (today if date is null), optionally for one mechanic. */
    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsForDay(LocalDate date, String mechanicCode) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        LocalDateTime from = day.atStartOfDay();
        LocalDateTime to = day.plusDays(1).atStartOfDay().minusNanos(1);
        if (mechanicCode == null || mechanicCode.isBlank()) {
            return appointmentRepository.findByStartTimeBetweenOrderByStartTimeAsc(from, to);
        }
        return appointmentRepository.findByMechanic_CodeAndStartTimeBetweenOrderByStartTimeAsc(mechanicCode, from, to);
    }

    @Transactional(readOnly = true)
    public List<Appointment> getAppointmentsForCustomer(String customerCode) {
        customerService.getCustomer(customerCode); // 404 if the customer does not exist
        return appointmentRepository.findByCustomer_CodeOrderByStartTimeDesc(customerCode);
    }

    /** For reminders (step B6): pending/confirmed appointments starting between from and to. */
    @Transactional(readOnly = true)
    public List<Appointment> getUpcomingActiveAppointments(LocalDateTime from, LocalDateTime to) {
        return appointmentRepository.findByStatusInAndStartTimeBetween(ACTIVE_STATUSES, from, to);
    }

    private void requireFrontDesk() {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
    }

    private Appointment changeStatus(String code, AppointmentStatus target, String performedBy) {
        Appointment appointment = getAppointment(code);
        boolean needsStarted = target == AppointmentStatus.COMPLETED || target == AppointmentStatus.MISSED;
        if (needsStarted && !appointment.hasStarted(LocalDateTime.now(clock))) {
            throw new InvalidRequestException("Appointment " + code + " has not started yet, so it cannot be marked "
                    + target);
        }
        AppointmentStatus previous = appointment.getStatus();
        appointment.changeStatus(target);
        auditService.recordStatusChange(ENTITY_TYPE, code, previous, target, performedBy);
        return appointment;
    }

    /**
     * Throws if the mechanic has another active appointment that overlaps [start, end).
     * excludeId: the appointment being rescheduled, so it does not clash with itself.
     */
    private void ensureNoConflict(Mechanic mechanic, LocalDateTime start, LocalDateTime end, Long excludeId) {
        LocalDateTime earliestPossibleStart = start.minusMinutes(Appointment.MAX_DURATION_MINUTES);
        appointmentRepository
                .findByMechanic_CodeAndStatusInAndStartTimeBetween(mechanic.getCode(), ACTIVE_STATUSES,
                        earliestPossibleStart, end)
                .stream()
                .filter(other -> excludeId == null || !Objects.equals(other.getId(), excludeId))
                .filter(other -> other.overlapsWith(start, end))
                .findFirst()
                .ifPresent(other -> {
                    throw new AppointmentConflictException(mechanic.getCode(), other.getCode(),
                            other.getStartTime(), other.getEndTime());
                });
    }

    private void requireFuture(LocalDateTime startTime) {
        if (startTime == null || !startTime.isAfter(LocalDateTime.now(clock))) {
            throw new InvalidRequestException("Appointment start time must be in the future");
        }
    }
}

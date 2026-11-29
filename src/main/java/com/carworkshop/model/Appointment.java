package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.AppointmentStatus;
import com.carworkshop.model.enums.AppointmentType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireBetween;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/** A time slot booked with a mechanic for a customer's vehicle. */
@Entity
@Table(name = "appointments")
public class Appointment {

    public static final int MIN_DURATION_MINUTES = 15;
    public static final int MAX_DURATION_MINUTES = 480;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. APT-1001. */
    @Column(unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "customer_id", nullable = false)
    private Customer customer;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mechanic_id", nullable = false)
    private Mechanic mechanic;

    @Column(nullable = false)
    private LocalDateTime startTime;

    @Column(nullable = false)
    private int durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "appointment_type", nullable = false, length = 20)
    private AppointmentType type;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private AppointmentStatus status;

    @Column(length = 500)
    private String notes;

    /** Required by JPA only. */
    protected Appointment() {
    }

    public Appointment(Customer customer, Vehicle vehicle, Mechanic mechanic, LocalDateTime startTime,
                       int durationMinutes, AppointmentType type, String notes) {
        this.customer = requireNonNull(customer, "Customer");
        this.vehicle = requireNonNull(vehicle, "Vehicle");
        this.mechanic = requireNonNull(mechanic, "Mechanic");
        if (!vehicle.isOwnedBy(customer)) {
            throw new InvalidRequestException("Vehicle " + vehicle.getLicensePlate()
                    + " does not belong to customer " + customer.getFullName());
        }
        this.startTime = requireNonNull(startTime, "Start time");
        this.durationMinutes = validateDuration(durationMinutes);
        this.type = requireNonNull(type, "Appointment type");
        this.notes = optionalText(notes);
        this.status = AppointmentStatus.PENDING;
    }

    public static int validateDuration(int minutes) {
        return requireBetween(minutes, MIN_DURATION_MINUTES, MAX_DURATION_MINUTES, "Duration (minutes)");
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Appointment already has code " + this.code);
        }
        this.code = requireText(code, "Appointment code");
    }

    public LocalDateTime getEndTime() {
        return startTime.plusMinutes(durationMinutes);
    }

    /**
     * True when the two time ranges share at least one minute.
     * Touching ranges (10:00-11:00 and 11:00-12:00) do NOT overlap.
     */
    public boolean overlapsWith(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return startTime.isBefore(otherEnd) && otherStart.isBefore(getEndTime());
    }

    public boolean hasStarted(LocalDateTime now) {
        return !now.isBefore(startTime);
    }

    public boolean canBeRescheduled() {
        return status.blocksTimeSlot();
    }

    /**
     * Moves the appointment. It goes back to PENDING, because the customer
     * has to confirm the new time. The service checks conflicts before calling this.
     */
    public void reschedule(LocalDateTime newStartTime, int newDurationMinutes) {
        if (!canBeRescheduled()) {
            throw new InvalidStatusTransitionException("Appointment " + code + " is " + status
                    + " and can no longer be rescheduled");
        }
        this.startTime = requireNonNull(newStartTime, "Start time");
        this.durationMinutes = validateDuration(newDurationMinutes);
        this.status = AppointmentStatus.PENDING;
    }

    public void changeStatus(AppointmentStatus target) {
        requireNonNull(target, "Status");
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException("appointment", code, status, target);
        }
        this.status = target;
    }

    public void changeNotes(String newNotes) {
        this.notes = optionalText(newNotes);
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Customer getCustomer() {
        return customer;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Mechanic getMechanic() {
        return mechanic;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public AppointmentType getType() {
        return type;
    }

    public AppointmentStatus getStatus() {
        return status;
    }

    public String getNotes() {
        return notes;
    }
}

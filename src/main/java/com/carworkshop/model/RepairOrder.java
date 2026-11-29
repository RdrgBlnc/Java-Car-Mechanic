package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.RepairOrderStatus;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * A repair order (RO-1001): the work done on one vehicle during one visit.
 * It holds several jobs (engine, bodywork, electrical), each with its own mechanics and hours.
 * The life cycle is defined in {@link RepairOrderStatus}.
 */
@Entity
@Table(name = "repair_orders")
public class RepairOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. RO-1001. */
    @Column(unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "vehicle_id", nullable = false)
    private Vehicle vehicle;

    /** Optional: the appointment the car came in with. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "appointment_id")
    private Appointment appointment;

    /** What the customer reported, e.g. "Noise when braking". */
    @Column(nullable = false, length = 500)
    private String problemDescription;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private RepairOrderStatus status;

    @Column(nullable = false)
    private LocalDateTime openedAt;

    @Column(nullable = false, length = 40)
    private String openedBy;

    /** Set when the order becomes COMPLETED (used for the "car ready" notice and mechanic pay). */
    private LocalDateTime completedAt;

    @OneToMany(mappedBy = "repairOrder", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<RepairJob> jobs = new ArrayList<>();

    /** Required by JPA only. */
    protected RepairOrder() {
    }

    public RepairOrder(Vehicle vehicle, String problemDescription, LocalDateTime openedAt, String openedBy) {
        this.vehicle = requireNonNull(vehicle, "Vehicle");
        this.problemDescription = requireText(problemDescription, "Problem description");
        this.openedAt = requireNonNull(openedAt, "Opening time");
        this.openedBy = requireText(openedBy, "Opened by");
        this.status = RepairOrderStatus.OPEN;
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Repair order already has code " + this.code);
        }
        this.code = requireText(code, "Repair order code");
    }

    /** Links the order to the appointment the car came in with. It must be for the same vehicle. */
    public void linkAppointment(Appointment linkedAppointment) {
        requireNonNull(linkedAppointment, "Appointment");
        Vehicle appointmentVehicle = linkedAppointment.getVehicle();
        boolean sameVehicle = appointmentVehicle == vehicle
                || (vehicle.getId() != null && vehicle.getId().equals(appointmentVehicle.getId()));
        if (!sameVehicle) {
            throw new InvalidRequestException("Appointment "
                    + linkedAppointment.getCode() + " is for a different vehicle");
        }
        this.appointment = linkedAppointment;
    }

    /** Jobs can be added until the work is finished. */
    public boolean acceptsNewJobs() {
        return status == RepairOrderStatus.OPEN
                || status == RepairOrderStatus.QUOTED
                || status == RepairOrderStatus.APPROVED
                || status == RepairOrderStatus.IN_PROGRESS;
    }

    public void addJob(RepairJob job) {
        requireNonNull(job, "Job");
        if (!acceptsNewJobs()) {
            throw new InvalidStatusTransitionException("Repair order " + code + " is " + status
                    + ": no more jobs can be added");
        }
        job.attachTo(this);
        jobs.add(job);
    }

    /**
     * Moves the order through its life cycle.
     * An order can only be COMPLETED when it has at least one job and every job is finished.
     */
    public void changeStatus(RepairOrderStatus target, LocalDateTime now) {
        requireNonNull(target, "Status");
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException("repair order", code, status, target);
        }
        if (target == RepairOrderStatus.COMPLETED) {
            if (jobs.isEmpty()) {
                throw new InvalidStatusTransitionException("Repair order " + code
                        + " has no jobs and cannot be completed");
            }
            if (!allJobsCompleted()) {
                throw new InvalidStatusTransitionException("Repair order " + code
                        + " still has unfinished jobs");
            }
            this.completedAt = requireNonNull(now, "Completion time");
        }
        this.status = target;
    }

    public void changeProblemDescription(String newDescription) {
        this.problemDescription = requireText(newDescription, "Problem description");
    }

    /**
     * Removes a job that was added by mistake. Only while jobs can still be added, and only when
     * nothing has been recorded on it yet: otherwise costs and mechanic pay would lose their history.
     * Without this, a forgotten empty job would block the order forever (it cannot be completed
     * without hours, and an IN_PROGRESS order cannot be cancelled).
     */
    public void removeJob(RepairJob job) {
        requireNonNull(job, "Job");
        if (!acceptsNewJobs()) {
            throw new InvalidStatusTransitionException("Repair order " + code + " is " + status
                    + ": jobs can no longer be removed");
        }
        if (!jobs.contains(job)) {
            throw new InvalidRequestException("Job #" + job.getId() + " does not belong to repair order " + code);
        }
        if (job.hasRecordedWork()) {
            throw new InvalidRequestException("Job #" + job.getId()
                    + " already has work recorded on it and cannot be removed");
        }
        jobs.remove(job);
    }

    public boolean allJobsCompleted() {
        return jobs.stream().allMatch(RepairJob::isCompleted);
    }

    /** Total hours logged on all jobs. */
    public BigDecimal getTotalHours() {
        return jobs.stream()
                .map(RepairJob::getTotalHours)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    /** Hours logged per mechanic code, across all jobs. Used to split pay on shared orders (F7). */
    public Map<String, BigDecimal> getHoursByMechanic() {
        Map<String, BigDecimal> result = new LinkedHashMap<>();
        for (RepairJob job : jobs) {
            for (WorkLog log : job.getWorkLogs()) {
                result.merge(log.getMechanic().getCode(), log.getHours(), BigDecimal::add);
            }
        }
        return result;
    }

    /** All mechanics assigned to at least one job of this order (no duplicates). */
    public List<Mechanic> getAssignedMechanics() {
        List<Mechanic> result = new ArrayList<>();
        for (RepairJob job : jobs) {
            for (Mechanic mechanic : job.getMechanics()) {
                if (result.stream().noneMatch(m -> RepairJob.sameMechanic(m, mechanic))) {
                    result.add(mechanic);
                }
            }
        }
        return result;
    }

    public Customer getCustomer() {
        return vehicle.getCustomer();
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Vehicle getVehicle() {
        return vehicle;
    }

    public Appointment getAppointment() {
        return appointment;
    }

    public String getProblemDescription() {
        return problemDescription;
    }

    public RepairOrderStatus getStatus() {
        return status;
    }

    public LocalDateTime getOpenedAt() {
        return openedAt;
    }

    public String getOpenedBy() {
        return openedBy;
    }

    public LocalDateTime getCompletedAt() {
        return completedAt;
    }

    public List<RepairJob> getJobs() {
        return Collections.unmodifiableList(jobs);
    }
}

package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.Specialty;
import jakarta.persistence.CascadeType;
import jakarta.persistence.Column;
import jakarta.persistence.DiscriminatorColumn;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Inheritance;
import jakarta.persistence.InheritanceType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToMany;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * One piece of work inside a repair order. Each subclass belongs to exactly one {@link Specialty},
 * and only mechanics of that specialty can be assigned to it and log hours on it.
 *
 * All job types are stored in one table ("single table" inheritance) with a "job_type" column,
 * so a repair order can load all its jobs with one query.
 */
@Entity
@Table(name = "repair_jobs")
@Inheritance(strategy = InheritanceType.SINGLE_TABLE)
@DiscriminatorColumn(name = "job_type", length = 20)
public abstract class RepairJob {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_order_id", nullable = false)
    private RepairOrder repairOrder;

    @Column(nullable = false, length = 300)
    private String description;

    /** Labour estimate in hours, used for the quote (F6). */
    @Column(nullable = false, precision = 6, scale = 2)
    private BigDecimal estimatedHours;

    @Column(nullable = false)
    private boolean completed;

    /** Several mechanics can work on the same job (all with the job's specialty). */
    @ManyToMany
    @JoinTable(name = "repair_job_mechanics",
            joinColumns = @JoinColumn(name = "repair_job_id"),
            inverseJoinColumns = @JoinColumn(name = "mechanic_id"))
    @OrderBy("id ASC")
    private List<Mechanic> mechanics = new ArrayList<>();

    @OneToMany(mappedBy = "job", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<WorkLog> workLogs = new ArrayList<>();

    /** Required by JPA only. */
    protected RepairJob() {
    }

    protected RepairJob(String description, BigDecimal estimatedHours) {
        this.description = requireText(description, "Job description");
        this.estimatedHours = WorkLog.validateHours(estimatedHours, "Estimated hours", WorkLog.MAX_ESTIMATED_HOURS);
    }

    /** The specialty a mechanic needs to work on this job. */
    public abstract Specialty getRequiredSpecialty();

    /** Short label for lists and the API, e.g. "Engine". */
    public String getJobType() {
        return getRequiredSpecialty().getLabel();
    }

    /** Called by RepairOrder.addJob only. */
    void attachTo(RepairOrder order) {
        if (this.repairOrder != null) {
            throw new IllegalStateException("Job already belongs to order " + repairOrder.getCode());
        }
        this.repairOrder = order;
    }

    public void assignMechanic(Mechanic mechanic) {
        requireNonNull(mechanic, "Mechanic");
        requireOpen();
        if (!mechanic.isActive()) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode() + " is not active");
        }
        if (!mechanic.hasSpecialty(getRequiredSpecialty())) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode() + " (" + mechanic.getSpecialty()
                    + ") cannot be assigned to a " + getRequiredSpecialty() + " job");
        }
        if (isAssigned(mechanic)) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode() + " is already assigned to this job");
        }
        mechanics.add(mechanic);
    }

    /** A mechanic who already logged hours stays assigned, so the pay split keeps working. */
    public void unassignMechanic(Mechanic mechanic) {
        requireNonNull(mechanic, "Mechanic");
        requireOpen();
        if (workLogs.stream().anyMatch(log -> sameMechanic(log.getMechanic(), mechanic))) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode()
                    + " has logged hours on this job and cannot be removed");
        }
        if (!mechanics.removeIf(m -> sameMechanic(m, mechanic))) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode() + " is not assigned to this job");
        }
    }

    /**
     * Records hours worked. The order must be IN_PROGRESS, the job not finished,
     * and the mechanic assigned to this job.
     */
    public WorkLog logWork(Mechanic mechanic, BigDecimal hours, LocalDate workDate, String notes,
                           LocalDateTime loggedAt, String loggedBy) {
        requireNonNull(mechanic, "Mechanic");
        requireOpen();
        if (!repairOrder.getStatus().acceptsWork()) {
            throw new InvalidStatusTransitionException("Repair order " + repairOrder.getCode() + " is "
                    + repairOrder.getStatus() + ": hours can only be logged while it is IN_PROGRESS");
        }
        if (!isAssigned(mechanic)) {
            throw new InvalidRequestException("Mechanic " + mechanic.getCode() + " is not assigned to this job");
        }
        WorkLog log = new WorkLog(this, mechanic, hours, workDate, notes, loggedAt, loggedBy);
        workLogs.add(log);
        return log;
    }

    public void markCompleted() {
        requireOpen();
        if (workLogs.isEmpty()) {
            throw new InvalidStatusTransitionException("A job with no logged hours cannot be completed");
        }
        this.completed = true;
    }

    /** Re-opens a finished job, e.g. when the customer reports the problem is still there. */
    public void reopen() {
        if (!completed) {
            throw new InvalidStatusTransitionException("Job is not completed");
        }
        if (!repairOrder.getStatus().acceptsWork()) {
            throw new InvalidStatusTransitionException("Repair order " + repairOrder.getCode() + " is "
                    + repairOrder.getStatus() + ": its jobs can no longer be re-opened");
        }
        this.completed = false;
    }

    public void updateDetails(String newDescription, BigDecimal newEstimatedHours) {
        requireOpen();
        this.description = requireText(newDescription, "Job description");
        this.estimatedHours = WorkLog.validateHours(newEstimatedHours, "Estimated hours",
                WorkLog.MAX_ESTIMATED_HOURS);
    }

    /** True when hours have been logged on this job (it can then no longer be removed from the order). */
    public boolean hasRecordedWork() {
        return !workLogs.isEmpty();
    }

    public boolean isAssigned(Mechanic mechanic) {
        return mechanics.stream().anyMatch(m -> sameMechanic(m, mechanic));
    }

    public BigDecimal getTotalHours() {
        return workLogs.stream()
                .map(WorkLog::getHours)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    public BigDecimal getHoursOf(Mechanic mechanic) {
        return workLogs.stream()
                .filter(log -> sameMechanic(log.getMechanic(), mechanic))
                .map(WorkLog::getHours)
                .reduce(BigDecimal.ZERO.setScale(2), BigDecimal::add);
    }

    private void requireOpen() {
        if (completed) {
            throw new InvalidStatusTransitionException("Job is already completed: re-open it first");
        }
    }

    /** Same object, or same database ID (works with Hibernate proxies). */
    static boolean sameMechanic(Mechanic a, Mechanic b) {
        if (a == b) {
            return true;
        }
        if (a == null || b == null) {
            return false;
        }
        return a.getId() != null && Objects.equals(a.getId(), b.getId());
    }

    protected static String cleanOptional(String text) {
        return optionalText(text);
    }

    public Long getId() {
        return id;
    }

    public RepairOrder getRepairOrder() {
        return repairOrder;
    }

    public String getDescription() {
        return description;
    }

    public BigDecimal getEstimatedHours() {
        return estimatedHours;
    }

    public boolean isCompleted() {
        return completed;
    }

    public List<Mechanic> getMechanics() {
        return Collections.unmodifiableList(mechanics);
    }

    public List<WorkLog> getWorkLogs() {
        return Collections.unmodifiableList(workLogs);
    }
}

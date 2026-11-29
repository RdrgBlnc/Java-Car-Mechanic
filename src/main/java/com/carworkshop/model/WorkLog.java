package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * Hours a mechanic worked on a job on a given day.
 * Actual labour cost (F6) = hours x the mechanic's hourly rate; mechanic pay (F7) is split by these hours.
 * Work logs are never edited: a mistake is fixed by the service with a correcting entry or by deleting it.
 */
@Entity
@Table(name = "work_logs")
public class WorkLog {

    /** One entry cannot exceed one working day. */
    public static final BigDecimal MAX_HOURS_PER_ENTRY = new BigDecimal("12.00");
    public static final BigDecimal MAX_ESTIMATED_HOURS = new BigDecimal("200.00");

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_job_id", nullable = false)
    private RepairJob job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "mechanic_id", nullable = false)
    private Mechanic mechanic;

    @Column(nullable = false, precision = 5, scale = 2)
    private BigDecimal hours;

    @Column(nullable = false)
    private LocalDate workDate;

    @Column(length = 300)
    private String notes;

    @Column(nullable = false)
    private LocalDateTime loggedAt;

    /** Username of whoever entered the hours (the mechanic or a supervisor). */
    @Column(nullable = false, length = 40)
    private String loggedBy;

    /** Required by JPA only. */
    protected WorkLog() {
    }

    /** Created through RepairJob.logWork, which checks the business rules. */
    WorkLog(RepairJob job, Mechanic mechanic, BigDecimal hours, LocalDate workDate, String notes,
            LocalDateTime loggedAt, String loggedBy) {
        this.job = requireNonNull(job, "Job");
        this.mechanic = requireNonNull(mechanic, "Mechanic");
        this.hours = validateHours(hours, "Hours", MAX_HOURS_PER_ENTRY);
        this.loggedAt = requireNonNull(loggedAt, "Logging time");
        this.workDate = requireNonNull(workDate, "Work date");
        if (workDate.isAfter(loggedAt.toLocalDate())) {
            throw new InvalidRequestException("Hours cannot be logged for a future date (" + workDate + ")");
        }
        this.notes = optionalText(notes);
        this.loggedBy = requireText(loggedBy, "Logged by");
    }

    /** Hours must be greater than zero, at most {@code max}, rounded to 2 decimals. */
    public static BigDecimal validateHours(BigDecimal value, String fieldName, BigDecimal max) {
        requireNonNull(value, fieldName);
        if (value.signum() <= 0) {
            throw new InvalidRequestException(fieldName + " must be greater than zero");
        }
        if (value.compareTo(max) > 0) {
            throw new InvalidRequestException(fieldName + " cannot be more than " + max);
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Labour cost of this entry at the mechanic's current rate. */
    public BigDecimal getLabourCost() {
        return hours.multiply(mechanic.getHourlyRate()).setScale(2, RoundingMode.HALF_UP);
    }

    public Long getId() {
        return id;
    }

    public RepairJob getJob() {
        return job;
    }

    public Mechanic getMechanic() {
        return mechanic;
    }

    public BigDecimal getHours() {
        return hours;
    }

    public LocalDate getWorkDate() {
        return workDate;
    }

    public String getNotes() {
        return notes;
    }

    public LocalDateTime getLoggedAt() {
        return loggedAt;
    }

    public String getLoggedBy() {
        return loggedBy;
    }
}

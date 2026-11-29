package com.carworkshop.model;

import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.PartUsageStatus;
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

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.requireBetween;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * A spare part on a repair job (F5/F6): "2 x PRT-0001 on job #7".
 * Linked to the job, like {@link WorkLog}, so each specialty's costs stay separate;
 * the order is reached through {@code job.getRepairOrder()}.
 *
 * The unit price is copied when the part is added, so a later price change in the catalogue
 * does not change quotes or invoices that were already calculated.
 * The stock changes happen here, together with the status change, so they can never get out of step.
 */
@Entity
@Table(name = "part_usages")
public class PartUsage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_job_id", nullable = false)
    private RepairJob job;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "spare_part_id", nullable = false)
    private SparePart part;

    @Column(nullable = false)
    private int quantity;

    /** Price per unit when the part was added (EUR). */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal unitPrice;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PartUsageStatus status;

    @Column(nullable = false)
    private LocalDateTime addedAt;

    @Column(nullable = false, length = 40)
    private String addedBy;

    private LocalDateTime updatedAt;

    /** Required by JPA only. */
    protected PartUsage() {
    }

    /** A new usage is PLANNED: it only counts in the quote. Call reserve() or consume() to touch the stock. */
    public PartUsage(RepairJob job, SparePart part, int quantity, LocalDateTime addedAt, String addedBy) {
        this.job = requireNonNull(job, "Job");
        this.part = requireNonNull(part, "Spare part");
        this.quantity = requireBetween(quantity, 1, SparePart.MAX_QUANTITY, "Quantity");
        this.unitPrice = part.getUnitPrice();
        this.addedAt = requireNonNull(addedAt, "Added at");
        this.addedBy = requireText(addedBy, "Added by");
        this.status = PartUsageStatus.PLANNED;
    }

    /** PLANNED -> RESERVED: the units are held in stock for this order. */
    public void reserve(LocalDateTime now) {
        moveTo(PartUsageStatus.RESERVED, now);
        part.reserve(quantity);
    }

    /** PLANNED or RESERVED -> CONSUMED: the units leave the stock and will be invoiced. */
    public void consume(LocalDateTime now) {
        PartUsageStatus previous = status;
        moveTo(PartUsageStatus.CONSUMED, now);
        if (previous == PartUsageStatus.RESERVED) {
            part.consumeReserved(quantity);
        } else {
            part.consumeAvailable(quantity);
        }
    }

    /** PLANNED or RESERVED -> RELEASED: not needed any more; reserved units go back to available. */
    public void release(LocalDateTime now) {
        PartUsageStatus previous = status;
        moveTo(PartUsageStatus.RELEASED, now);
        if (previous == PartUsageStatus.RESERVED) {
            part.releaseReservation(quantity);
        }
    }

    private void moveTo(PartUsageStatus target, LocalDateTime now) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException("part usage", describe(), status, target);
        }
        this.status = target;
        this.updatedAt = requireNonNull(now, "Current time");
    }

    /** unitPrice x quantity, 2 decimals. */
    public BigDecimal getLineTotal() {
        return unitPrice.multiply(BigDecimal.valueOf(quantity)).setScale(2, RoundingMode.HALF_UP);
    }

    public boolean isEstimate() {
        return status.isEstimate();
    }

    public boolean isConsumed() {
        return status == PartUsageStatus.CONSUMED;
    }

    public String describe() {
        return quantity + " x " + part.getCode();
    }

    public Long getId() {
        return id;
    }

    public RepairJob getJob() {
        return job;
    }

    public SparePart getPart() {
        return part;
    }

    public int getQuantity() {
        return quantity;
    }

    public BigDecimal getUnitPrice() {
        return unitPrice;
    }

    public PartUsageStatus getStatus() {
        return status;
    }

    public LocalDateTime getAddedAt() {
        return addedAt;
    }

    public String getAddedBy() {
        return addedBy;
    }

    public LocalDateTime getUpdatedAt() {
        return updatedAt;
    }
}

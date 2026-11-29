package com.carworkshop.model;

import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.QuoteStatus;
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
import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNegativeAmount;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * The estimate given to the customer before the work (F6), e.g. QUO-0001.
 * Total = estimated labour + estimated parts. The APPROVED quote is the customer's budget:
 * the actual cost is compared with it, and invoicing more than it needs an explicit confirmation.
 *
 * A quote is a separate record from the invoice and the payments (Appendix E of the brief):
 * quoted, invoiced and paid are three different amounts.
 */
@Entity
@Table(name = "quotes")
public class Quote {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. QUO-0001. */
    @Column(unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_order_id", nullable = false)
    private RepairOrder repairOrder;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal labourAmount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal partsAmount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private QuoteStatus status;

    @Column(nullable = false)
    private LocalDateTime createdAt;

    @Column(nullable = false, length = 40)
    private String createdBy;

    private LocalDateTime sentAt;

    /** When the customer's decision (approved / rejected) was recorded. */
    private LocalDateTime decidedAt;

    @Column(length = 40)
    private String decidedBy;

    @Column(length = 300)
    private String notes;

    /** Required by JPA only. */
    protected Quote() {
    }

    public Quote(RepairOrder repairOrder, BigDecimal labourAmount, BigDecimal partsAmount,
                 LocalDateTime createdAt, String createdBy) {
        this.repairOrder = requireNonNull(repairOrder, "Repair order");
        setAmounts(labourAmount, partsAmount);
        this.createdAt = requireNonNull(createdAt, "Created at");
        this.createdBy = requireText(createdBy, "Created by");
        this.status = QuoteStatus.DRAFT;
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Quote already has code " + this.code);
        }
        this.code = requireText(code, "Quote code");
    }

    /** Only a DRAFT can be recalculated: once sent, the customer has seen the amounts. */
    public void recalculate(BigDecimal newLabour, BigDecimal newParts) {
        if (status != QuoteStatus.DRAFT) {
            throw new InvalidStatusTransitionException("Quote " + code + " is " + status
                    + ": only a DRAFT can be recalculated");
        }
        setAmounts(newLabour, newParts);
    }

    public void send(LocalDateTime now) {
        moveTo(QuoteStatus.SENT);
        this.sentAt = requireNonNull(now, "Current time");
    }

    /** Records that the customer accepted the quote. */
    public void approve(LocalDateTime now, String recordedBy) {
        moveTo(QuoteStatus.APPROVED);
        recordDecision(now, recordedBy);
    }

    /** The customer said no, or a newer quote replaced this one. */
    public void reject(LocalDateTime now, String recordedBy, String reason) {
        moveTo(QuoteStatus.REJECTED);
        recordDecision(now, recordedBy);
        this.notes = optionalText(reason);
    }

    public void changeNotes(String newNotes) {
        this.notes = optionalText(newNotes);
    }

    private void moveTo(QuoteStatus target) {
        if (!status.canTransitionTo(target)) {
            throw new InvalidStatusTransitionException("quote", code, status, target);
        }
        this.status = target;
    }

    private void recordDecision(LocalDateTime now, String recordedBy) {
        this.decidedAt = requireNonNull(now, "Current time");
        this.decidedBy = requireText(recordedBy, "Recorded by");
    }

    private void setAmounts(BigDecimal labour, BigDecimal parts) {
        this.labourAmount = requireNonNegativeAmount(labour, "Labour amount");
        this.partsAmount = requireNonNegativeAmount(parts, "Parts amount");
    }

    public BigDecimal getTotalAmount() {
        return labourAmount.add(partsAmount);
    }

    public boolean isApproved() {
        return status == QuoteStatus.APPROVED;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public RepairOrder getRepairOrder() {
        return repairOrder;
    }

    public BigDecimal getLabourAmount() {
        return labourAmount;
    }

    public BigDecimal getPartsAmount() {
        return partsAmount;
    }

    public QuoteStatus getStatus() {
        return status;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getCreatedBy() {
        return createdBy;
    }

    public LocalDateTime getSentAt() {
        return sentAt;
    }

    public LocalDateTime getDecidedAt() {
        return decidedAt;
    }

    public String getDecidedBy() {
        return decidedBy;
    }

    public String getNotes() {
        return notes;
    }
}

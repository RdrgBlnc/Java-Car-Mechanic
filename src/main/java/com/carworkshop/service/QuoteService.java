package com.carworkshop.service;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.exception.QuoteNotFoundException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.repository.QuoteRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * F6 quotes: the estimate the customer approves before the work starts.
 *
 * <pre>
 * create (DRAFT) -> send (SENT, order OPEN -> QUOTED) -> approve (APPROVED, order -> APPROVED, parts reserved)
 *                                                    \-> reject (REJECTED, order back to OPEN)
 * </pre>
 * Changes: RECEPTIONIST or ADMIN (they record the customer's answer). Reading: any signed-in user.
 * A new quote replaces (rejects) any older DRAFT or SENT quote of the same order.
 */
@Service
@Transactional
public class QuoteService {

    static final String ENTITY_TYPE = "Quote";
    static final Set<RepairOrderStatus> QUOTABLE = EnumSet.of(RepairOrderStatus.OPEN, RepairOrderStatus.QUOTED);
    static final Set<QuoteStatus> PENDING = EnumSet.of(QuoteStatus.DRAFT, QuoteStatus.SENT);

    private final QuoteRepository quoteRepository;
    private final PartUsageRepository partUsageRepository;
    private final RepairOrderService repairOrderService;
    private final CostCalculator calculator;
    private final AccessPolicy accessPolicy;
    private final RecordLockService lockService;
    private final AuditService auditService;
    private final Clock clock;

    public QuoteService(QuoteRepository quoteRepository, PartUsageRepository partUsageRepository,
                        RepairOrderService repairOrderService, CostCalculator calculator,
                        AccessPolicy accessPolicy, RecordLockService lockService,
                        AuditService auditService, Clock clock) {
        this.quoteRepository = quoteRepository;
        this.partUsageRepository = partUsageRepository;
        this.repairOrderService = repairOrderService;
        this.calculator = calculator;
        this.accessPolicy = accessPolicy;
        this.lockService = lockService;
        this.auditService = auditService;
        this.clock = clock;
    }

    /** Labour = job estimates x rate; parts = planned parts. Starts as a DRAFT. */
    public Quote createQuote(String orderCode, String notes) {
        AppUser user = requireFrontDesk();
        RepairOrder order = repairOrderService.getOrder(orderCode);
        if (!QUOTABLE.contains(order.getStatus())) {
            throw new InvalidStatusTransitionException("Repair order " + orderCode + " is " + order.getStatus()
                    + ": a quote can only be made while it is OPEN or QUOTED");
        }
        if (order.getJobs().isEmpty()) {
            throw new InvalidRequestException("Add at least one job to repair order " + orderCode
                    + " before making a quote");
        }
        LocalDateTime now = now();
        for (Quote older : quoteRepository.findByRepairOrder_IdAndStatusIn(order.getId(), PENDING)) {
            QuoteStatus before = older.getStatus();
            older.reject(now, user.getUsername(), "Replaced by a newer quote");
            auditService.record(ENTITY_TYPE, older.getCode(), AuditAction.REJECTED, "status",
                    before, QuoteStatus.REJECTED, user.getUsername());
        }

        List<PartUsage> usages = partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(order.getId());
        Quote quote = new Quote(order, calculator.estimatedLabour(order), calculator.estimatedParts(usages),
                now, user.getUsername());
        quote.changeNotes(notes);
        Quote saved = quoteRepository.save(quote);
        saved.assignCode(BusinessCode.QUOTE.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), user.getUsername());
        return saved;
    }

    /** A DRAFT is recalculated after jobs or parts change. */
    public Quote recalculate(String quoteCode) {
        AppUser user = requireFrontDesk();
        Quote quote = getQuote(quoteCode);
        RepairOrder order = quote.getRepairOrder();
        BigDecimal oldLabour = quote.getLabourAmount();
        BigDecimal oldParts = quote.getPartsAmount();
        List<PartUsage> usages = partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(order.getId());
        quote.recalculate(calculator.estimatedLabour(order), calculator.estimatedParts(usages));
        auditService.recordFieldChange(ENTITY_TYPE, quoteCode, "labourAmount", oldLabour,
                quote.getLabourAmount(), user.getUsername());
        auditService.recordFieldChange(ENTITY_TYPE, quoteCode, "partsAmount", oldParts,
                quote.getPartsAmount(), user.getUsername());
        return quote;
    }

    /** Given to the customer: the order becomes QUOTED. */
    public Quote send(String quoteCode) {
        AppUser user = requireFrontDesk();
        Quote quote = getQuote(quoteCode);
        RepairOrder order = quote.getRepairOrder();
        requireOrderNotLockedByOthers(order, user);
        quote.send(now());
        auditService.recordStatusChange(ENTITY_TYPE, quoteCode, QuoteStatus.DRAFT, QuoteStatus.SENT, user.getUsername());
        if (order.getStatus() == RepairOrderStatus.OPEN) {
            repairOrderService.transition(order, RepairOrderStatus.QUOTED, user.getUsername());
        }
        return quote;
    }

    /**
     * The customer accepts: the quote becomes their budget, the order becomes APPROVED and its planned
     * parts are reserved. Not enough stock for a part = 422 and nothing is approved.
     */
    public Quote approve(String quoteCode) {
        AppUser user = requireFrontDesk();
        Quote quote = getQuote(quoteCode);
        RepairOrder order = quote.getRepairOrder();
        if (order.getStatus() != RepairOrderStatus.QUOTED) {
            throw new InvalidStatusTransitionException("Repair order " + order.getCode() + " is " + order.getStatus()
                    + ": only a QUOTED order can have its quote approved");
        }
        requireOrderNotLockedByOthers(order, user);
        quote.approve(now(), user.getUsername());
        auditService.record(ENTITY_TYPE, quoteCode, AuditAction.APPROVED, "status", QuoteStatus.SENT,
                QuoteStatus.APPROVED, user.getUsername());
        repairOrderService.transition(order, RepairOrderStatus.APPROVED, user.getUsername());
        return quote;
    }

    /** The customer says no. If no other quote is waiting, the order goes back to OPEN for a new quote. */
    public Quote reject(String quoteCode, String reason) {
        AppUser user = requireFrontDesk();
        Quote quote = getQuote(quoteCode);
        RepairOrder order = quote.getRepairOrder();
        QuoteStatus before = quote.getStatus();
        quote.reject(now(), user.getUsername(), reason);
        auditService.record(ENTITY_TYPE, quoteCode, AuditAction.REJECTED, "status", before,
                QuoteStatus.REJECTED, user.getUsername());
        boolean otherQuoteWaiting = quoteRepository
                .findByRepairOrder_IdAndStatusIn(order.getId(), EnumSet.of(QuoteStatus.SENT)).stream()
                .anyMatch(other -> other != quote);
        if (order.getStatus() == RepairOrderStatus.QUOTED && !otherQuoteWaiting) {
            requireOrderNotLockedByOthers(order, user);
            repairOrderService.transition(order, RepairOrderStatus.OPEN, user.getUsername());
        }
        return quote;
    }

    @Transactional(readOnly = true)
    public Quote getQuote(String code) {
        return quoteRepository.findByCode(code).orElseThrow(() -> new QuoteNotFoundException(code));
    }

    /** All quotes of an order, newest first. */
    @Transactional(readOnly = true)
    public List<Quote> listForOrder(String orderCode) {
        RepairOrder order = repairOrderService.getOrder(orderCode);
        return quoteRepository.findByRepairOrder_IdOrderByIdDesc(order.getId());
    }

    private AppUser requireFrontDesk() {
        return accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
    }

    private void requireOrderNotLockedByOthers(RepairOrder order, AppUser user) {
        lockService.requireNotLockedByOthers(RepairOrderService.ORDER_LOCK, order.getCode(), user.getUsername());
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

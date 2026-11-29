package com.carworkshop.service;

import com.carworkshop.dto.request.PartUsageRequest;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.exception.PartUsageNotFoundException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.PartUsageStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.service.event.RepairJobRemoving;
import com.carworkshop.service.event.RepairOrderStatusChanged;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * F5/F6: spare parts on repair jobs, and the stock they reserve or use.
 *
 * What happens when a part is added depends on the order's status:
 * <ul>
 *   <li>OPEN / QUOTED: the part is PLANNED (it only counts in the quote). RECEPTIONIST, PARTS_MANAGER, ADMIN.</li>
 *   <li>APPROVED: the part is RESERVED straight away. Same roles.</li>
 *   <li>IN_PROGRESS: the part is CONSUMED (used now, taken from stock). A MECHANIC of the job's specialty,
 *       PARTS_MANAGER or ADMIN.</li>
 *   <li>Any later status: parts can no longer be added.</li>
 * </ul>
 * It also reacts to repair-order events: approving the order reserves its planned parts (422 if there is
 * not enough stock, and the approval is rolled back); cancelling or completing the order releases the parts
 * that were not used; removing a job deletes its unused part lines (or refuses if parts were used on it).
 */
@Service
@Transactional
public class PartUsageService {

    private static final Logger log = LoggerFactory.getLogger(PartUsageService.class);
    static final String JOB_ENTITY_TYPE = "RepairJob";

    static final Set<RepairOrderStatus> PLANNING_STATUSES = EnumSet.of(
            RepairOrderStatus.OPEN, RepairOrderStatus.QUOTED, RepairOrderStatus.APPROVED);

    /** A part line plus the over-quote warning to show to the user, if any. */
    public record PartLineResult(PartUsage usage, String costWarning) {
    }

    private final PartUsageRepository partUsageRepository;
    private final SparePartService sparePartService;
    private final RepairOrderService repairOrderService;
    private final CostService costService;
    private final AccessPolicy accessPolicy;
    private final RecordLockService lockService;
    private final AuditService auditService;
    private final Clock clock;

    public PartUsageService(PartUsageRepository partUsageRepository, SparePartService sparePartService,
                            RepairOrderService repairOrderService, CostService costService,
                            AccessPolicy accessPolicy, RecordLockService lockService,
                            AuditService auditService, Clock clock) {
        this.partUsageRepository = partUsageRepository;
        this.sparePartService = sparePartService;
        this.repairOrderService = repairOrderService;
        this.costService = costService;
        this.accessPolicy = accessPolicy;
        this.lockService = lockService;
        this.auditService = auditService;
        this.clock = clock;
    }

    // ---------- Used by the API ----------

    public PartLineResult addPart(String orderCode, Long jobId, PartUsageRequest request) {
        RepairJob job = repairOrderService.getJob(orderCode, jobId);
        RepairOrderStatus status = job.getRepairOrder().getStatus();
        AppUser user;
        if (status == RepairOrderStatus.IN_PROGRESS) {
            user = accessPolicy.requireCanEditJob(job, UserRole.PARTS_MANAGER, UserRole.ADMIN);
        } else if (PLANNING_STATUSES.contains(status)) {
            user = requirePlanner();
        } else {
            throw new InvalidStatusTransitionException("Repair order " + orderCode + " is " + status
                    + ": parts can no longer be added");
        }
        requireJobNotLockedByOthers(job, user);

        SparePart part = sparePartService.getActivePart(request.partCode());
        LocalDateTime now = now();
        PartUsage usage = new PartUsage(job, part, request.quantity(), now, user.getUsername());
        if (status == RepairOrderStatus.APPROVED) {
            usage.reserve(now);
        } else if (status == RepairOrderStatus.IN_PROGRESS) {
            usage.consume(now);
        }
        PartUsage saved = partUsageRepository.save(usage);
        audit(job, null, saved.describe() + " " + saved.getStatus(), user.getUsername());
        sparePartService.warnIfLow(part);
        return withWarning(saved);
    }

    /** A RESERVED (or PLANNED) part is used during the work. The order must be IN_PROGRESS. */
    public PartLineResult consumePart(String orderCode, Long jobId, Long usageId) {
        RepairJob job = repairOrderService.getJob(orderCode, jobId);
        RepairOrder order = job.getRepairOrder();
        if (order.getStatus() != RepairOrderStatus.IN_PROGRESS) {
            throw new InvalidStatusTransitionException("Repair order " + orderCode + " is " + order.getStatus()
                    + ": parts can only be used while it is IN_PROGRESS");
        }
        AppUser user = accessPolicy.requireCanEditJob(job, UserRole.PARTS_MANAGER, UserRole.ADMIN);
        requireJobNotLockedByOthers(job, user);
        PartUsage usage = getUsage(job, usageId);
        String before = usage.getStatus().name();
        usage.consume(now());
        audit(job, usage.describe() + " " + before, usage.describe() + " " + usage.getStatus(), user.getUsername());
        sparePartService.warnIfLow(usage.getPart());
        return withWarning(usage);
    }

    /** Takes a part that was not used off the job; reserved units go back to stock. Used parts cannot be removed. */
    public PartUsage removePart(String orderCode, Long jobId, Long usageId) {
        RepairJob job = repairOrderService.getJob(orderCode, jobId);
        AppUser user = requirePlanner();
        requireJobNotLockedByOthers(job, user);
        PartUsage usage = getUsage(job, usageId);
        String before = usage.getStatus().name();
        usage.release(now());
        audit(job, usage.describe() + " " + before, usage.describe() + " " + usage.getStatus(), user.getUsername());
        return usage;
    }

    @Transactional(readOnly = true)
    public List<PartUsage> listForOrder(String orderCode) {
        RepairOrder order = repairOrderService.getOrder(orderCode);
        return partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(order.getId());
    }

    // ---------- Reactions to repair-order events ----------

    /** Runs inside the same transaction as the status change: an exception here rolls the change back. */
    @EventListener
    public void onOrderStatusChanged(RepairOrderStatusChanged event) {
        RepairOrderStatus target = event.to();
        if (target != RepairOrderStatus.APPROVED && target != RepairOrderStatus.CANCELLED
                && target != RepairOrderStatus.COMPLETED) {
            return;
        }
        LocalDateTime now = now();
        for (PartUsage usage : partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(event.order().getId())) {
            if (target == RepairOrderStatus.APPROVED && usage.getStatus() == PartUsageStatus.PLANNED) {
                usage.reserve(now); // InsufficientStockException (422) cancels the approval
                audit(usage.getJob(), usage.describe() + " PLANNED", usage.describe() + " RESERVED", event.performedBy());
            } else if (target != RepairOrderStatus.APPROVED && usage.isEstimate()) {
                String before = usage.getStatus().name();
                usage.release(now);
                audit(usage.getJob(), usage.describe() + " " + before, usage.describe() + " RELEASED",
                        event.performedBy());
            }
        }
    }

    /** A job can only be removed when no parts were used on it; its unused part lines are deleted with it. */
    @EventListener
    public void onJobRemoving(RepairJobRemoving event) {
        RepairJob job = event.job();
        List<PartUsage> usages = partUsageRepository.findByJob_IdOrderByIdAsc(job.getId());
        if (usages.stream().anyMatch(PartUsage::isConsumed)) {
            throw new InvalidRequestException("Job #" + job.getId()
                    + " has spare parts used on it and cannot be removed");
        }
        LocalDateTime now = now();
        for (PartUsage usage : usages) {
            if (usage.isEstimate()) {
                usage.release(now);
            }
        }
        if (!usages.isEmpty()) {
            log.info("Removing {} part line(s) of job #{} ({})", usages.size(), job.getId(), event.performedBy());
            partUsageRepository.deleteAll(usages);
        }
    }

    // ---------- Helpers ----------

    private AppUser requirePlanner() {
        return accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.PARTS_MANAGER, UserRole.ADMIN);
    }

    private void requireJobNotLockedByOthers(RepairJob job, AppUser user) {
        lockService.requireNotLockedByOthers(RepairOrderService.JOB_LOCK, RepairOrderService.jobRef(job),
                user.getUsername());
    }

    private PartUsage getUsage(RepairJob job, Long usageId) {
        return partUsageRepository.findByIdAndJob_Id(usageId, job.getId())
                .orElseThrow(() -> new PartUsageNotFoundException(job.getId(), usageId));
    }

    private PartLineResult withWarning(PartUsage usage) {
        return new PartLineResult(usage, costService.overQuoteWarning(usage.getJob().getRepairOrder()).orElse(null));
    }

    private void audit(RepairJob job, String oldValue, String newValue, String username) {
        auditService.record(JOB_ENTITY_TYPE, RepairOrderService.jobRef(job), AuditAction.UPDATED, "parts",
                oldValue, newValue, username);
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

package com.carworkshop.service;

import com.carworkshop.dto.request.RepairJobRequest;
import com.carworkshop.dto.request.RepairJobUpdateRequest;
import com.carworkshop.dto.request.RepairOrderRequest;
import com.carworkshop.dto.request.WorkLogRequest;
import com.carworkshop.exception.ActiveRepairOrderExistsException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.RepairJobNotFoundException;
import com.carworkshop.exception.RepairOrderNotFoundException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.ElectricalJob;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.WorkLog;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.RepairJobRepository;
import com.carworkshop.repository.RepairOrderRepository;
import com.carworkshop.repository.WorkLogRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.service.event.RepairJobRemoving;
import com.carworkshop.service.event.RepairOrderStatusChanged;
import com.carworkshop.service.notification.NotificationService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * F2: open a repair order for a vehicle, add jobs, assign mechanics, log hours.
 *
 * Every change checks the current user through {@link AccessPolicy} and is written to the audit log.
 * The business rules themselves (specialty of assigned mechanics, when hours can be logged...)
 * live in the entities, so they hold whoever calls them.
 *
 * Locking (F8): editing the order itself (status, jobs list, mechanics) takes the lock on the order;
 * editing one job (details, complete, re-open) takes the lock on that job. Logging hours only checks
 * that nobody else is editing the job, so several mechanics can log hours on a shared job.
 * Locks are taken after the permission check, so a user who may not edit never blocks a record.
 *
 * Events: after every status change a {@link RepairOrderStatusChanged} is published, and before a job is
 * removed a {@link RepairJobRemoving}, so other modules (parts, billing) can react without this class
 * depending on them.
 */
@Service
@Transactional
public class RepairOrderService {

    static final String ENTITY_TYPE = "RepairOrder";
    static final String JOB_ENTITY_TYPE = "RepairJob";

    /** Lock record types (RecordLock.recordType). */
    public static final String ORDER_LOCK = "RepairOrder";
    public static final String JOB_LOCK = "RepairJob";

    /** Orders that still occupy the vehicle: a second one cannot be opened. */
    static final Set<RepairOrderStatus> ACTIVE_STATUSES = EnumSet.of(
            RepairOrderStatus.OPEN, RepairOrderStatus.QUOTED,
            RepairOrderStatus.APPROVED, RepairOrderStatus.IN_PROGRESS);

    /** Set by invoicing and payments (Person C) through {@link #transition}, not by the status endpoint. */
    static final Set<RepairOrderStatus> SET_BY_BILLING = EnumSet.of(
            RepairOrderStatus.INVOICED, RepairOrderStatus.CLOSED);

    private final RepairOrderRepository repairOrderRepository;
    private final RepairJobRepository repairJobRepository;
    private final WorkLogRepository workLogRepository;
    private final VehicleService vehicleService;
    private final MechanicService mechanicService;
    private final AppointmentService appointmentService;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;
    private final RecordLockService lockService;
    private final NotificationService notificationService;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    public RepairOrderService(RepairOrderRepository repairOrderRepository, RepairJobRepository repairJobRepository,
                              WorkLogRepository workLogRepository, VehicleService vehicleService,
                              MechanicService mechanicService, AppointmentService appointmentService,
                              AuditService auditService, AccessPolicy accessPolicy,
                              RecordLockService lockService, NotificationService notificationService,
                              ApplicationEventPublisher eventPublisher, Clock clock) {
        this.repairOrderRepository = repairOrderRepository;
        this.repairJobRepository = repairJobRepository;
        this.workLogRepository = workLogRepository;
        this.vehicleService = vehicleService;
        this.mechanicService = mechanicService;
        this.appointmentService = appointmentService;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
        this.lockService = lockService;
        this.notificationService = notificationService;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    // ---------- Orders ----------

    public RepairOrder openOrder(RepairOrderRequest request) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        Vehicle vehicle = vehicleService.getVehicle(request.vehicleCode());
        repairOrderRepository.findFirstByVehicle_IdAndStatusIn(vehicle.getId(), ACTIVE_STATUSES)
                .ifPresent(existing -> {
                    throw new ActiveRepairOrderExistsException(vehicle.getCode(), existing.getCode());
                });

        RepairOrder order = new RepairOrder(vehicle, request.problemDescription(), now(), user.getUsername());
        if (request.appointmentCode() != null && !request.appointmentCode().isBlank()) {
            Appointment appointment = appointmentService.getAppointment(request.appointmentCode().trim());
            order.linkAppointment(appointment);
        }

        RepairOrder saved = repairOrderRepository.save(order);
        saved.assignCode(BusinessCode.REPAIR_ORDER.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), user.getUsername());
        return saved;
    }

    @Transactional(readOnly = true)
    public RepairOrder getOrder(String code) {
        return repairOrderRepository.findByCode(code)
                .orElseThrow(() -> new RepairOrderNotFoundException(code));
    }

    /** Filters are optional and used in this order of priority: vehicle, customer, mechanic, status. */
    @Transactional(readOnly = true)
    public List<RepairOrder> findOrders(String vehicleCode, String customerCode, String mechanicCode,
                                        RepairOrderStatus status) {
        if (hasText(vehicleCode)) {
            return repairOrderRepository.findByVehicle_CodeOrderByOpenedAtDesc(vehicleCode.trim());
        }
        if (hasText(customerCode)) {
            return repairOrderRepository.findByVehicle_Customer_CodeOrderByOpenedAtDesc(customerCode.trim());
        }
        if (hasText(mechanicCode)) {
            return repairOrderRepository.findDistinctByJobs_Mechanics_CodeOrderByOpenedAtDesc(mechanicCode.trim());
        }
        if (status != null) {
            return repairOrderRepository.findByStatusOrderByOpenedAtAsc(status);
        }
        return repairOrderRepository.findByStatusInOrderByOpenedAtAsc(ACTIVE_STATUSES);
    }

    /**
     * Status change from the API.
     * IN_PROGRESS / COMPLETED: reception, admin, or a mechanic assigned to the order.
     * Other statuses: reception or admin. INVOICED and CLOSED are set by invoicing/payments.
     */
    public RepairOrder changeStatus(String code, RepairOrderStatus target) {
        if (target == null) {
            throw new InvalidRequestException("Status is required");
        }
        if (SET_BY_BILLING.contains(target)) {
            throw new InvalidRequestException("Status " + target
                    + " is set automatically by invoicing and payments");
        }
        RepairOrder order = getOrder(code);
        boolean workStatus = target == RepairOrderStatus.IN_PROGRESS || target == RepairOrderStatus.COMPLETED;
        AppUser user = accessPolicy.requireCurrentUser();
        if (workStatus && user.hasRole(UserRole.MECHANIC)) {
            Mechanic mechanic = accessPolicy.requireCurrentMechanic();
            boolean assigned = order.getJobs().stream().anyMatch(job -> job.isAssigned(mechanic));
            if (!assigned) {
                throw new UnauthorizedActionException("Mechanic " + mechanic.getCode()
                        + " is not assigned to repair order " + code);
            }
        } else {
            accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        }
        lockService.acquireFor(ORDER_LOCK, code, user.getUsername());
        return transition(order, target, user.getUsername());
    }

    /**
     * For other services (quotes, invoices, payments): changes the status without the API role checks
     * and without taking the lock. The life-cycle rules of {@link RepairOrderStatus} still apply.
     */
    public RepairOrder transition(RepairOrder order, RepairOrderStatus target, String performedBy) {
        RepairOrderStatus previous = order.getStatus();
        order.changeStatus(target, now());
        auditService.recordStatusChange(ENTITY_TYPE, order.getCode(), previous, target, performedBy);
        eventPublisher.publishEvent(new RepairOrderStatusChanged(order, previous, target, performedBy));
        if (target == RepairOrderStatus.COMPLETED) {
            notificationService.notifyCarReady(order); // F4: never throws
        }
        return order;
    }

    // ---------- Jobs ----------

    public RepairJob addJob(String orderCode, RepairJobRequest request) {
        RepairOrder order = getOrder(orderCode);
        RepairJob job = buildJob(request);
        AppUser user = accessPolicy.requireCanEditJob(job, UserRole.RECEPTIONIST, UserRole.ADMIN);
        lockService.acquireFor(ORDER_LOCK, orderCode, user.getUsername());
        order.addJob(job);
        RepairJob saved = repairJobRepository.save(job);
        auditService.record(ENTITY_TYPE, orderCode, AuditAction.UPDATED, "jobs", null,
                describe(saved), user.getUsername());
        return saved;
    }

    public RepairJob updateJob(String orderCode, Long jobId, RepairJobUpdateRequest request) {
        RepairJob job = getJob(orderCode, jobId);
        AppUser user = accessPolicy.requireCanEditJob(job, UserRole.ADMIN);
        lockService.acquireFor(JOB_LOCK, jobRef(job), user.getUsername());
        String oldDescription = job.getDescription();
        BigDecimal oldEstimate = job.getEstimatedHours();
        job.updateDetails(request.description(), request.estimatedHours());
        String jobRef = jobRef(job);
        auditService.recordFieldChange(JOB_ENTITY_TYPE, jobRef, "description", oldDescription,
                job.getDescription(), user.getUsername());
        auditService.recordFieldChange(JOB_ENTITY_TYPE, jobRef, "estimatedHours", oldEstimate,
                job.getEstimatedHours(), user.getUsername());
        return job;
    }

    /**
     * Removes a job added by mistake (no hours recorded yet). RECEPTIONIST or ADMIN, like adding mechanics.
     * Takes the order lock, and fails if someone else is editing that job right now.
     */
    public void removeJob(String orderCode, Long jobId) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        RepairJob job = getJob(orderCode, jobId);
        String jobRef = jobRef(job);
        lockService.requireNotLockedByOthers(JOB_LOCK, jobRef, user.getUsername());
        lockService.acquireFor(ORDER_LOCK, orderCode, user.getUsername());
        String description = describe(job);
        eventPublisher.publishEvent(new RepairJobRemoving(job, user.getUsername()));
        job.getRepairOrder().removeJob(job);
        auditService.record(ENTITY_TYPE, orderCode, AuditAction.UPDATED, "jobs", description, null,
                user.getUsername());
    }

    public RepairJob assignMechanic(String orderCode, Long jobId, String mechanicCode) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        RepairJob job = getJob(orderCode, jobId);
        Mechanic mechanic = mechanicService.getMechanic(mechanicCode);
        lockService.acquireFor(ORDER_LOCK, orderCode, user.getUsername());
        job.assignMechanic(mechanic);
        auditService.record(JOB_ENTITY_TYPE, jobRef(job), AuditAction.UPDATED, "mechanics", null,
                mechanic.getCode(), user.getUsername());
        return job;
    }

    public RepairJob unassignMechanic(String orderCode, Long jobId, String mechanicCode) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        RepairJob job = getJob(orderCode, jobId);
        Mechanic mechanic = mechanicService.getMechanic(mechanicCode);
        lockService.acquireFor(ORDER_LOCK, orderCode, user.getUsername());
        job.unassignMechanic(mechanic);
        auditService.record(JOB_ENTITY_TYPE, jobRef(job), AuditAction.UPDATED, "mechanics",
                mechanic.getCode(), null, user.getUsername());
        return job;
    }

    public RepairJob completeJob(String orderCode, Long jobId) {
        RepairJob job = getJob(orderCode, jobId);
        AppUser user = accessPolicy.requireCanEditJob(job, UserRole.ADMIN);
        lockService.acquireFor(JOB_LOCK, jobRef(job), user.getUsername());
        job.markCompleted();
        auditService.record(JOB_ENTITY_TYPE, jobRef(job), AuditAction.STATUS_CHANGED, "completed",
                false, true, user.getUsername());
        return job;
    }

    public RepairJob reopenJob(String orderCode, Long jobId) {
        RepairJob job = getJob(orderCode, jobId);
        AppUser user = accessPolicy.requireCanEditJob(job, UserRole.ADMIN);
        lockService.acquireFor(JOB_LOCK, jobRef(job), user.getUsername());
        job.reopen();
        auditService.record(JOB_ENTITY_TYPE, jobRef(job), AuditAction.STATUS_CHANGED, "completed",
                true, false, user.getUsername());
        return job;
    }

    @Transactional(readOnly = true)
    public RepairJob getJob(String orderCode, Long jobId) {
        return repairJobRepository.findByIdAndRepairOrder_Code(jobId, orderCode)
                .orElseThrow(() -> {
                    getOrder(orderCode); // 404 for the order itself if that is what is missing
                    return new RepairJobNotFoundException(orderCode, jobId);
                });
    }

    // ---------- Hours ----------

    /** The current mechanic logs their own hours on a job of their specialty. */
    public WorkLog logHours(String orderCode, Long jobId, WorkLogRequest request) {
        RepairJob job = getJob(orderCode, jobId);
        Mechanic mechanic = accessPolicy.requireCanWorkOn(job);
        String username = accessPolicy.currentUsername();
        lockService.requireNotLockedByOthers(JOB_LOCK, jobRef(job), username);
        LocalDateTime now = now();
        LocalDate workDate = request.workDate() != null ? request.workDate() : now.toLocalDate();

        WorkLog log = job.logWork(mechanic, request.hours(), workDate, request.notes(), now, username);
        WorkLog saved = workLogRepository.save(log);
        auditService.record(JOB_ENTITY_TYPE, jobRef(job), AuditAction.UPDATED, "hours", null,
                mechanic.getCode() + " " + saved.getHours().toPlainString() + "h on " + workDate, username);
        return saved;
    }

    @Transactional(readOnly = true)
    public List<WorkLog> getWorkLogs(String orderCode) {
        getOrder(orderCode); // 404 if unknown
        return workLogRepository.findByJob_RepairOrder_CodeOrderByWorkDateAscIdAsc(orderCode);
    }

    // ---------- Locks (F8) ----------

    /** Lock status of the order itself, for any user (read-only access is always allowed). */
    @Transactional(readOnly = true)
    public RecordLockService.LockStatus getOrderLock(String orderCode) {
        getOrder(orderCode);
        return lockService.getStatus(ORDER_LOCK, orderCode);
    }

    /** Takes the order lock explicitly ("start editing"). Same users who may edit the order. */
    public RecordLockService.LockStatus lockOrder(String orderCode) {
        RepairOrder order = getOrder(orderCode);
        AppUser user = accessPolicy.requireCurrentUser();
        if (user.hasRole(UserRole.MECHANIC)) {
            Mechanic mechanic = accessPolicy.requireCurrentMechanic();
            if (order.getJobs().stream().noneMatch(job -> job.isAssigned(mechanic))) {
                throw new UnauthorizedActionException("Mechanic " + mechanic.getCode()
                        + " is not assigned to repair order " + orderCode);
            }
        } else {
            accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        }
        return lockService.acquire(ORDER_LOCK, orderCode);
    }

    public void unlockOrder(String orderCode) {
        getOrder(orderCode);
        lockService.release(ORDER_LOCK, orderCode);
    }

    @Transactional(readOnly = true)
    public RecordLockService.LockStatus getJobLock(String orderCode, Long jobId) {
        return lockService.getStatus(JOB_LOCK, jobRef(getJob(orderCode, jobId)));
    }

    /** Takes a job lock explicitly. Same users who may edit the job (B4 specialty rule). */
    public RecordLockService.LockStatus lockJob(String orderCode, Long jobId) {
        RepairJob job = getJob(orderCode, jobId);
        accessPolicy.requireCanEditJob(job, UserRole.ADMIN);
        return lockService.acquire(JOB_LOCK, jobRef(job));
    }

    public void unlockJob(String orderCode, Long jobId) {
        lockService.release(JOB_LOCK, jobRef(getJob(orderCode, jobId)));
    }

    // ---------- Helpers ----------

    static RepairJob buildJob(RepairJobRequest request) {
        if (request.type() == null) {
            throw new InvalidRequestException("Job type is required (ENGINE, BODYWORK or ELECTRICAL)");
        }
        return switch (request.type()) {
            case ENGINE -> new EngineJob(request.description(), request.estimatedHours(), request.component());
            case BODYWORK -> new BodyworkJob(request.description(), request.estimatedHours(), request.bodyArea(),
                    Boolean.TRUE.equals(request.paintRequired()));
            case ELECTRICAL -> new ElectricalJob(request.description(), request.estimatedHours(),
                    request.electricalSystem(), request.faultCode());
        };
    }

    /** "RO-1001/JOB-7": how jobs are identified in the audit log. */
    static String jobRef(RepairJob job) {
        return job.getRepairOrder().getCode() + "/JOB-" + job.getId();
    }

    private static String describe(RepairJob job) {
        return job.getRequiredSpecialty() + " job #" + job.getId() + ": " + job.getDescription();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }

    private static boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}

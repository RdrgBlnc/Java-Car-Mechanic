package com.carworkshop.controller;

import com.carworkshop.dto.request.AssignMechanicRequest;
import com.carworkshop.dto.request.RepairJobRequest;
import com.carworkshop.dto.request.RepairJobUpdateRequest;
import com.carworkshop.dto.request.RepairOrderRequest;
import com.carworkshop.dto.request.RepairOrderStatusRequest;
import com.carworkshop.dto.request.WorkLogRequest;
import com.carworkshop.dto.response.RepairJobResponse;
import com.carworkshop.dto.response.RepairOrderResponse;
import com.carworkshop.dto.response.WorkLogResponse;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.service.RecordLockService;
import com.carworkshop.service.RepairOrderService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * F2 repair orders. Thin controller: the service checks who the user is (X-User-Id via UserContext)
 * and what they may do (AccessPolicy).
 */
@RestController
@RequestMapping("/api/repair-orders")
public class RepairOrderController {

    private final RepairOrderService repairOrderService;

    public RepairOrderController(RepairOrderService repairOrderService) {
        this.repairOrderService = repairOrderService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public RepairOrderResponse open(@Valid @RequestBody RepairOrderRequest request) {
        return RepairOrderResponse.from(repairOrderService.openOrder(request));
    }

    /**
     * GET /api/repair-orders?vehicle=VEH-0001 | ?customer=CUS-0001 | ?mechanic=MEC-001 | ?status=IN_PROGRESS
     * No filter = all active orders (OPEN, QUOTED, APPROVED, IN_PROGRESS).
     */
    @GetMapping
    public List<RepairOrderResponse> list(@RequestParam(required = false) String vehicle,
                                          @RequestParam(required = false) String customer,
                                          @RequestParam(required = false) String mechanic,
                                          @RequestParam(required = false) RepairOrderStatus status) {
        return repairOrderService.findOrders(vehicle, customer, mechanic, status).stream()
                .map(RepairOrderResponse::from).toList();
    }

    @GetMapping("/{code}")
    public RepairOrderResponse get(@PathVariable String code) {
        return RepairOrderResponse.from(repairOrderService.getOrder(code));
    }

    @PatchMapping("/{code}/status")
    public RepairOrderResponse changeStatus(@PathVariable String code,
                                            @Valid @RequestBody RepairOrderStatusRequest request) {
        return RepairOrderResponse.from(repairOrderService.changeStatus(code, request.status()));
    }

    // ---------- Jobs ----------

    @PostMapping("/{code}/jobs")
    @ResponseStatus(HttpStatus.CREATED)
    public RepairJobResponse addJob(@PathVariable String code, @Valid @RequestBody RepairJobRequest request) {
        return RepairJobResponse.from(repairOrderService.addJob(code, request));
    }

    @PutMapping("/{code}/jobs/{jobId}")
    public RepairJobResponse updateJob(@PathVariable String code, @PathVariable Long jobId,
                                       @Valid @RequestBody RepairJobUpdateRequest request) {
        return RepairJobResponse.from(repairOrderService.updateJob(code, jobId, request));
    }

    /** Removes a job added by mistake (only if no hours were logged on it). */
    @DeleteMapping("/{code}/jobs/{jobId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removeJob(@PathVariable String code, @PathVariable Long jobId) {
        repairOrderService.removeJob(code, jobId);
    }

    @PostMapping("/{code}/jobs/{jobId}/mechanics")
    public RepairJobResponse assignMechanic(@PathVariable String code, @PathVariable Long jobId,
                                            @Valid @RequestBody AssignMechanicRequest request) {
        return RepairJobResponse.from(repairOrderService.assignMechanic(code, jobId, request.mechanicCode()));
    }

    @DeleteMapping("/{code}/jobs/{jobId}/mechanics/{mechanicCode}")
    public RepairJobResponse unassignMechanic(@PathVariable String code, @PathVariable Long jobId,
                                              @PathVariable String mechanicCode) {
        return RepairJobResponse.from(repairOrderService.unassignMechanic(code, jobId, mechanicCode));
    }

    @PostMapping("/{code}/jobs/{jobId}/complete")
    public RepairJobResponse completeJob(@PathVariable String code, @PathVariable Long jobId) {
        return RepairJobResponse.from(repairOrderService.completeJob(code, jobId));
    }

    @PostMapping("/{code}/jobs/{jobId}/reopen")
    public RepairJobResponse reopenJob(@PathVariable String code, @PathVariable Long jobId) {
        return RepairJobResponse.from(repairOrderService.reopenJob(code, jobId));
    }

    // ---------- Hours ----------

    @PostMapping("/{code}/jobs/{jobId}/work-logs")
    @ResponseStatus(HttpStatus.CREATED)
    public WorkLogResponse logHours(@PathVariable String code, @PathVariable Long jobId,
                                    @Valid @RequestBody WorkLogRequest request) {
        return WorkLogResponse.from(repairOrderService.logHours(code, jobId, request));
    }

    @GetMapping("/{code}/work-logs")
    public List<WorkLogResponse> workLogs(@PathVariable String code) {
        return repairOrderService.getWorkLogs(code).stream().map(WorkLogResponse::from).toList();
    }

    // ---------- Locks (F8) ----------

    @GetMapping("/{code}/lock")
    public RecordLockService.LockStatus orderLock(@PathVariable String code) {
        return repairOrderService.getOrderLock(code);
    }

    /** Start editing: takes (or renews) the 15-minute lock. 409 if someone else is editing. */
    @PostMapping("/{code}/lock")
    public RecordLockService.LockStatus lockOrder(@PathVariable String code) {
        return repairOrderService.lockOrder(code);
    }

    /** Done editing: releases the lock (the holder, or an ADMIN to force it). */
    @DeleteMapping("/{code}/lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlockOrder(@PathVariable String code) {
        repairOrderService.unlockOrder(code);
    }

    @GetMapping("/{code}/jobs/{jobId}/lock")
    public RecordLockService.LockStatus jobLock(@PathVariable String code, @PathVariable Long jobId) {
        return repairOrderService.getJobLock(code, jobId);
    }

    @PostMapping("/{code}/jobs/{jobId}/lock")
    public RecordLockService.LockStatus lockJob(@PathVariable String code, @PathVariable Long jobId) {
        return repairOrderService.lockJob(code, jobId);
    }

    @DeleteMapping("/{code}/jobs/{jobId}/lock")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlockJob(@PathVariable String code, @PathVariable Long jobId) {
        repairOrderService.unlockJob(code, jobId);
    }
}

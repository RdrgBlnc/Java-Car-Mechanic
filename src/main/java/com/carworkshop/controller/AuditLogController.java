package com.carworkshop.controller;

import com.carworkshop.dto.response.AuditLogResponse;
import com.carworkshop.service.AuditLogService;
import com.carworkshop.service.AuditLogService.AuditQuery;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** F9 audit log view (read-only, FINANCE / ADMIN). */
@RestController
@RequestMapping("/api")
public class AuditLogController {

    private final AuditLogService auditLogService;

    public AuditLogController(AuditLogService auditLogService) {
        this.auditLogService = auditLogService;
    }

    /**
     * GET /api/audit?order=RO-1001&user=finance1&from=2026-12-01&to=2026-12-31&entityType=Quote&entityId=QUO-0001&limit=50
     * Every filter is optional; they are combined. Newest first.
     */
    @GetMapping("/audit")
    public AuditLogResponse search(
            @RequestParam(required = false) String order,
            @RequestParam(required = false) String user,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String entityType,
            @RequestParam(required = false) String entityId,
            @RequestParam(required = false) Integer limit) {
        return auditLogService.search(new AuditQuery(order, user, from, to, entityType, entityId, limit));
    }

    /** Shortcut: the whole history of one repair order (order, jobs, quotes, invoice, payments). */
    @GetMapping("/repair-orders/{code}/audit")
    public AuditLogResponse forOrder(@PathVariable String code,
                                     @RequestParam(required = false) Integer limit) {
        return auditLogService.search(new AuditQuery(code, null, null, null, null, null, limit));
    }
}

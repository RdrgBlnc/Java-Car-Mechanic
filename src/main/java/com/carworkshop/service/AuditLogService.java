package com.carworkshop.service;

import com.carworkshop.dto.response.AuditEntryResponse;
import com.carworkshop.dto.response.AuditLogResponse;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.AuditEntry;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Payment;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AuditEntryRepository;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.QuoteRepository;
import com.carworkshop.security.AccessPolicy;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * F9 audit log view: read-only. Writing stays in {@link AuditService}.
 *
 * <p>All filters are optional and combined with AND, newest entry first:
 * <ul>
 *   <li><b>order</b> (RO-1001): everything about that repair order: the order itself, its jobs
 *       (RO-1001/JOB-5), its quotes, invoice and payments, and force-released locks on it;</li>
 *   <li><b>user</b>: who made the change (username, any case);</li>
 *   <li><b>from / to</b>: dates, both included;</li>
 *   <li><b>entityType / entityId</b>: one kind of record (Quote) or one record (QUO-0001).</li>
 * </ul>
 * Only FINANCE and ADMIN may read the audit log: it shows rates, costs and who did what.
 */
@Service
@Transactional(readOnly = true)
public class AuditLogService {

    public static final int DEFAULT_LIMIT = 200;
    public static final int MAX_LIMIT = 1000;

    private final AuditEntryRepository auditEntryRepository;
    private final RepairOrderService repairOrderService;
    private final QuoteRepository quoteRepository;
    private final InvoiceRepository invoiceRepository;
    private final AccessPolicy accessPolicy;

    public AuditLogService(AuditEntryRepository auditEntryRepository, RepairOrderService repairOrderService,
                           QuoteRepository quoteRepository, InvoiceRepository invoiceRepository,
                           AccessPolicy accessPolicy) {
        this.auditEntryRepository = auditEntryRepository;
        this.repairOrderService = repairOrderService;
        this.quoteRepository = quoteRepository;
        this.invoiceRepository = invoiceRepository;
        this.accessPolicy = accessPolicy;
    }

    /** The filters of a search; every field may be null. */
    public record AuditQuery(String order, String user, LocalDate from, LocalDate to,
                             String entityType, String entityId, Integer limit) {
    }

    public AuditLogResponse search(AuditQuery query) {
        accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.ADMIN);
        int limit = validLimit(query.limit());
        if (query.from() != null && query.to() != null && query.from().isAfter(query.to())) {
            throw new InvalidRequestException("The 'from' date must not be after the 'to' date");
        }

        Specification<AuditEntry> spec = Specification.allOf(
                orderFilter(query.order()),
                userFilter(query.user()),
                dateFilter(query.from(), query.to()),
                textFilter("entityType", query.entityType()),
                textFilter("entityId", query.entityId()));
        PageRequest page = PageRequest.of(0, limit,
                Sort.by(Sort.Order.desc("performedAt"), Sort.Order.desc("id")));
        Page<AuditEntry> result = auditEntryRepository.findAll(spec, page);
        List<AuditEntryResponse> entries = result.getContent().stream().map(AuditEntryResponse::from).toList();
        return new AuditLogResponse(result.getTotalElements(), limit, entries);
    }

    /**
     * Every audit id that belongs to the order. Unknown order -> 404.
     * Jobs (RO-1001/JOB-5) and job locks (RepairJob:RO-1001/JOB-5) are matched by prefix.
     */
    private Specification<AuditEntry> orderFilter(String orderCode) {
        if (isBlank(orderCode)) {
            return null;
        }
        RepairOrder order = repairOrderService.getOrder(orderCode.trim().toUpperCase(Locale.ROOT));
        String code = order.getCode();
        Set<String> ids = new LinkedHashSet<>();
        ids.add(code);
        ids.add(RepairOrderService.ORDER_LOCK + ":" + code);
        for (Quote quote : quoteRepository.findByRepairOrder_IdOrderByIdDesc(order.getId())) {
            ids.add(quote.getCode());
        }
        invoiceRepository.findByRepairOrder_Id(order.getId()).ifPresent(invoice -> addInvoice(ids, invoice));

        return (root, cq, cb) -> cb.or(
                root.get("entityId").in(ids),
                cb.like(root.get("entityId"), code + "/%"),
                cb.like(root.get("entityId"), RepairOrderService.JOB_LOCK + ":" + code + "/%"));
    }

    private static void addInvoice(Set<String> ids, Invoice invoice) {
        ids.add(invoice.getCode());
        for (Payment payment : invoice.getPayments()) {
            ids.add(payment.getCode());
        }
    }

    /** Usernames are stored lower case (UserContext), but "system" and old entries may differ: ignore case. */
    private static Specification<AuditEntry> userFilter(String username) {
        if (isBlank(username)) {
            return null;
        }
        String wanted = username.trim().toLowerCase(Locale.ROOT);
        return (root, cq, cb) -> cb.equal(cb.lower(root.get("performedBy")), wanted);
    }

    private static Specification<AuditEntry> dateFilter(LocalDate from, LocalDate to) {
        if (from == null && to == null) {
            return null;
        }
        return (root, cq, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (from != null) {
                predicates.add(cb.greaterThanOrEqualTo(root.get("performedAt"), from.atStartOfDay()));
            }
            if (to != null) {
                predicates.add(cb.lessThanOrEqualTo(root.get("performedAt"), to.atTime(LocalTime.MAX)));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };
    }

    /** Exact match, ignoring case and surrounding spaces. */
    private static Specification<AuditEntry> textFilter(String field, String value) {
        if (isBlank(value)) {
            return null;
        }
        String wanted = value.trim().toLowerCase(Locale.ROOT);
        return (root, cq, cb) -> cb.equal(cb.lower(root.get(field)), wanted);
    }

    private static int validLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new InvalidRequestException("limit must be between 1 and " + MAX_LIMIT + " (was " + limit + ")");
        }
        return limit;
    }

    private static boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}

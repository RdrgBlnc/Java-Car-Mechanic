package com.carworkshop.service;

import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.exception.InvoiceNotFoundException;
import com.carworkshop.exception.QuoteExceededException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.PaymentStatus;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.InvoiceRepository;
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
import java.util.Optional;

/**
 * C4 invoices: the bill for a COMPLETED repair order, with the ACTUAL costs.
 *
 * Rules:
 * <ul>
 *   <li>Only FINANCE or ADMIN can issue an invoice; reading is open to everybody.</li>
 *   <li>The order must be COMPLETED, have an APPROVED quote, and no invoice yet (one invoice per order).</li>
 *   <li>If the actual cost is above the approved quote, the invoice is refused ({@link QuoteExceededException},
 *       422) unless the request says the customer accepted the difference ({@code acceptOverQuote}); that
 *       acceptance is audited.</li>
 *   <li>Issuing the invoice moves the order to INVOICED (through {@link RepairOrderService#transition},
 *       which does not need the order lock).</li>
 * </ul>
 */
@Service
@Transactional
public class InvoiceService {

    static final String ENTITY_TYPE = "Invoice";

    private final InvoiceRepository invoiceRepository;
    private final QuoteRepository quoteRepository;
    private final PartUsageRepository partUsageRepository;
    private final RepairOrderService repairOrderService;
    private final CostCalculator calculator;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;
    private final Clock clock;

    public InvoiceService(InvoiceRepository invoiceRepository, QuoteRepository quoteRepository,
                          PartUsageRepository partUsageRepository, RepairOrderService repairOrderService,
                          CostCalculator calculator, AccessPolicy accessPolicy, AuditService auditService,
                          Clock clock) {
        this.invoiceRepository = invoiceRepository;
        this.quoteRepository = quoteRepository;
        this.partUsageRepository = partUsageRepository;
        this.repairOrderService = repairOrderService;
        this.calculator = calculator;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
        this.clock = clock;
    }

    public Invoice createInvoice(String orderCode, boolean acceptOverQuote) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.ADMIN);
        RepairOrder order = repairOrderService.getOrder(orderCode);
        if (order.getStatus() != RepairOrderStatus.COMPLETED) {
            throw new InvalidStatusTransitionException("Repair order " + orderCode + " is " + order.getStatus()
                    + ": only COMPLETED orders can be invoiced");
        }
        if (invoiceRepository.existsByRepairOrder_Id(order.getId())) {
            throw new DuplicateResourceException("Invoice", "repair order", orderCode);
        }
        Quote quote = quoteRepository.findFirstByRepairOrder_IdAndStatus(order.getId(), QuoteStatus.APPROVED)
                .orElseThrow(() -> new InvalidRequestException("Repair order " + orderCode
                        + " has no approved quote: the customer must approve a quote before it is invoiced"));

        List<PartUsage> usages = partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(order.getId());
        BigDecimal labour = calculator.actualLabour(order);
        BigDecimal parts = calculator.actualParts(usages);
        BigDecimal actual = labour.add(parts);
        boolean overQuote = actual.compareTo(quote.getTotalAmount()) > 0;
        if (overQuote && !acceptOverQuote) {
            throw new QuoteExceededException(orderCode, quote.getTotalAmount(), actual);
        }

        Invoice invoice = new Invoice(order, quote, labour, parts, overQuote, now(), user.getUsername());
        Invoice saved = invoiceRepository.save(invoice);
        saved.assignCode(BusinessCode.INVOICE.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), user.getUsername());
        if (overQuote) {
            auditService.record(ENTITY_TYPE, saved.getCode(), AuditAction.APPROVED, "overQuote",
                    quote.getTotalAmount(), actual, user.getUsername());
        }
        repairOrderService.transition(order, RepairOrderStatus.INVOICED, user.getUsername());
        return saved;
    }

    @Transactional(readOnly = true)
    public Invoice getInvoice(String code) {
        return invoiceRepository.findByCode(code).orElseThrow(() -> new InvoiceNotFoundException(code));
    }

    @Transactional(readOnly = true)
    public Invoice getInvoiceForOrder(String orderCode) {
        RepairOrder order = repairOrderService.getOrder(orderCode);
        return invoiceRepository.findByRepairOrder_Id(order.getId())
                .orElseThrow(() -> new InvoiceNotFoundException("for repair order " + orderCode));
    }

    /** The order's invoice, if it has one (for pages that show "not invoiced yet"). */
    @Transactional(readOnly = true)
    public Optional<Invoice> findInvoiceForOrder(RepairOrder order) {
        return invoiceRepository.findByRepairOrder_Id(order.getId());
    }

    /** All invoices, newest first; or only the ones still (partly) unpaid, oldest first. */
    @Transactional(readOnly = true)
    public List<Invoice> listInvoices(boolean outstandingOnly) {
        if (outstandingOnly) {
            return invoiceRepository.findByStatusInOrderByIssuedAtAsc(
                    EnumSet.of(PaymentStatus.PENDING, PaymentStatus.PARTIALLY_PAID));
        }
        return invoiceRepository.findAllByOrderByIssuedAtDesc();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock);
    }
}

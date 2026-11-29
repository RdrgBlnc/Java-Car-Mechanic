package com.carworkshop.service;

import com.carworkshop.dto.request.PaymentRequest;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Payment;
import com.carworkshop.model.enums.PaymentStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.PaymentRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;

/**
 * C4 payments: money received for an invoice. The amount rules (positive, no overpayment) are in
 * {@link Invoice#registerPayment}. When the invoice is fully paid, the repair order is CLOSED.
 * FINANCE, RECEPTIONIST (payment at pick-up) or ADMIN.
 */
@Service
@Transactional
public class PaymentService {

    static final String ENTITY_TYPE = "Payment";

    private final PaymentRepository paymentRepository;
    private final InvoiceService invoiceService;
    private final RepairOrderService repairOrderService;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;
    private final Clock clock;

    public PaymentService(PaymentRepository paymentRepository, InvoiceService invoiceService,
                          RepairOrderService repairOrderService, AccessPolicy accessPolicy,
                          AuditService auditService, Clock clock) {
        this.paymentRepository = paymentRepository;
        this.invoiceService = invoiceService;
        this.repairOrderService = repairOrderService;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
        this.clock = clock;
    }

    public Payment recordPayment(String invoiceCode, PaymentRequest request) {
        AppUser user = accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.RECEPTIONIST, UserRole.ADMIN);
        Invoice invoice = invoiceService.getInvoice(invoiceCode);
        PaymentStatus before = invoice.getStatus();

        Payment payment = invoice.registerPayment(request.amount(), request.method(), request.reference(),
                LocalDateTime.now(clock), user.getUsername());
        Payment saved = paymentRepository.save(payment);
        saved.assignCode(BusinessCode.PAYMENT.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), user.getUsername());
        if (before != invoice.getStatus()) {
            auditService.recordStatusChange(InvoiceService.ENTITY_TYPE, invoiceCode, before, invoice.getStatus(),
                    user.getUsername());
        }
        if (invoice.isPaid()) {
            repairOrderService.transition(invoice.getRepairOrder(), RepairOrderStatus.CLOSED, user.getUsername());
        }
        return saved;
    }

    @Transactional(readOnly = true)
    public List<Payment> listPayments(String invoiceCode) {
        Invoice invoice = invoiceService.getInvoice(invoiceCode);
        return paymentRepository.findByInvoice_IdOrderByIdAsc(invoice.getId());
    }
}

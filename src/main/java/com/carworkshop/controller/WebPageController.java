package com.carworkshop.controller;

import com.carworkshop.dto.response.PaymentRuleResponse;
import com.carworkshop.model.Customer;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.AppointmentType;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.service.AppointmentService;
import com.carworkshop.service.AuditLogService;
import com.carworkshop.service.AuditLogService.AuditQuery;
import com.carworkshop.service.CostService;
import com.carworkshop.service.CustomerService;
import com.carworkshop.service.InvoiceService;
import com.carworkshop.service.MechanicPayService;
import com.carworkshop.service.MechanicService;
import com.carworkshop.service.PartUsageService;
import com.carworkshop.service.QuoteService;
import com.carworkshop.service.RepairOrderService;
import com.carworkshop.service.SparePartService;
import com.carworkshop.security.AccessPolicy;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Arrays;
import java.util.List;

/**
 * The web pages (Thymeleaf), linked from the navigation bar of every page.
 * The pages only read; their forms post to {@link WebActionController}. Every page requires a signed-in
 * user; mechanic pay and the audit log additionally need a FINANCE or ADMIN user signed in.
 */
@Controller
public class WebPageController {

    private final CustomerService customerService;
    private final AppointmentService appointmentService;
    private final MechanicService mechanicService;
    private final RepairOrderService repairOrderService;
    private final PartUsageService partUsageService;
    private final CostService costService;
    private final QuoteService quoteService;
    private final InvoiceService invoiceService;
    private final SparePartService sparePartService;
    private final MechanicPayService mechanicPayService;
    private final AuditLogService auditLogService;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public WebPageController(CustomerService customerService, AppointmentService appointmentService,
                             MechanicService mechanicService, RepairOrderService repairOrderService,
                             PartUsageService partUsageService, CostService costService, QuoteService quoteService,
                             InvoiceService invoiceService, SparePartService sparePartService,
                             MechanicPayService mechanicPayService, AuditLogService auditLogService,
                             AccessPolicy accessPolicy, Clock clock) {
        this.customerService = customerService;
        this.appointmentService = appointmentService;
        this.mechanicService = mechanicService;
        this.repairOrderService = repairOrderService;
        this.partUsageService = partUsageService;
        this.costService = costService;
        this.quoteService = quoteService;
        this.invoiceService = invoiceService;
        this.sparePartService = sparePartService;
        this.mechanicPayService = mechanicPayService;
        this.auditLogService = auditLogService;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    @GetMapping("/customers")
    public String customers(@RequestParam(required = false) String search, Model model) {
        requireSignedIn();
        model.addAttribute("search", search);
        model.addAttribute("customers", customerService.searchCustomers(search));
        return "customers";
    }

    @GetMapping("/customers/{code}")
    public String customer(@PathVariable String code, Model model) {
        requireSignedIn();
        Customer customer = customerService.getCustomer(code);
        model.addAttribute("customer", customer);
        model.addAttribute("appointments", appointmentService.getAppointmentsForCustomer(code));
        model.addAttribute("orders", repairOrderService.findOrders(null, code, null, null));
        return "customer";
    }

    @GetMapping("/appointments")
    public String appointments(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(required = false) String mechanic, Model model) {
        requireSignedIn();
        LocalDate day = date != null ? date : LocalDate.now(clock);
        model.addAttribute("date", day);
        model.addAttribute("previousDay", day.minusDays(1));
        model.addAttribute("nextDay", day.plusDays(1));
        model.addAttribute("mechanic", mechanic);
        model.addAttribute("mechanics", mechanicService.listActiveMechanics(null));
        model.addAttribute("appointments", appointmentService.getAppointmentsForDay(day, mechanic));
        // Booking form
        model.addAttribute("customers", customerService.searchCustomers(null));
        model.addAttribute("types", AppointmentType.values());
        model.addAttribute("defaultStart", nextFullHour(day));
        return "appointments";
    }

    @GetMapping("/mechanics")
    public String mechanics(Model model) {
        requireSignedIn();
        model.addAttribute("mechanics", mechanicService.listActiveMechanics(null));
        model.addAttribute("specialties", Specialty.values());
        return "mechanics";
    }

    /** Active orders by default; ?status=CLOSED etc. for one status. */
    @GetMapping("/repair-orders")
    public String repairOrders(@RequestParam(required = false) RepairOrderStatus status, Model model) {
        requireSignedIn();
        model.addAttribute("status", status);
        model.addAttribute("statuses", RepairOrderStatus.values());
        model.addAttribute("orders", repairOrderService.findOrders(null, null, null, status));
        model.addAttribute("customers", customerService.searchCustomers(null)); // "open an order" form
        return "repair-orders";
    }

    @GetMapping("/repair-orders/{code}")
    public String repairOrder(@PathVariable String code, Model model) {
        requireSignedIn();
        RepairOrder order = repairOrderService.getOrder(code);
        model.addAttribute("order", order);
        model.addAttribute("parts", partUsageService.listForOrder(code));
        model.addAttribute("costs", costService.summarize(order));
        model.addAttribute("quotes", quoteService.listForOrder(code));
        model.addAttribute("invoice", invoiceService.findInvoiceForOrder(order).orElse(null));
        model.addAttribute("lock", repairOrderService.getOrderLock(code));
        // Forms
        model.addAttribute("nextStatuses", nextStatuses(order));
        model.addAttribute("mechanics", mechanicService.listActiveMechanics(null));
        model.addAttribute("availableParts", sparePartService.listParts(null, false));
        model.addAttribute("specialties", Specialty.values());
        model.addAttribute("paymentMethods", PaymentMethod.values());
        model.addAttribute("today", LocalDate.now(clock));
        return "repair-order";
    }

    @GetMapping("/parts")
    public String parts(@RequestParam(required = false) String search,
                        @RequestParam(defaultValue = "false") boolean lowStock, Model model) {
        requireSignedIn();
        model.addAttribute("search", search);
        model.addAttribute("lowStock", lowStock);
        model.addAttribute("parts", sparePartService.listParts(search, lowStock));
        return "parts";
    }

    @GetMapping("/invoices")
    public String invoices(@RequestParam(defaultValue = "false") boolean outstanding, Model model) {
        requireSignedIn();
        model.addAttribute("outstanding", outstanding);
        model.addAttribute("invoices", invoiceService.listInvoices(outstanding));
        return "invoices";
    }

    /** F7 pay worksheet (FINANCE/ADMIN see everybody, a mechanic only their own pay). */
    @GetMapping("/mechanic-pay")
    public String mechanicPay(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                              @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                              @RequestParam(required = false) String mechanic, Model model) {
        requireSignedIn();
        model.addAttribute("statement", mechanicPayService.statement(from, to, mechanic));
        model.addAttribute("rule", PaymentRuleResponse.from(mechanicPayService.getCurrentRule()));
        model.addAttribute("ruleTypes", PaymentRuleType.values());
        model.addAttribute("mechanics", mechanicService.listActiveMechanics(null));
        model.addAttribute("mechanic", mechanic);
        return "mechanic-pay";
    }

    /** F9 audit log (FINANCE / ADMIN), newest first, with the same filters as GET /api/audit. */
    @GetMapping("/audit")
    public String audit(@RequestParam(required = false) String order,
                        @RequestParam(required = false) String user,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
                        @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
                        @RequestParam(required = false) String entityType, Model model) {
        requireSignedIn();
        model.addAttribute("log", auditLogService.search(new AuditQuery(order, user, from, to, entityType, null, 100)));
        model.addAttribute("order", order);
        model.addAttribute("user", user);
        model.addAttribute("from", from);
        model.addAttribute("to", to);
        model.addAttribute("entityType", entityType);
        return "audit";
    }

    /** The statuses the order can move to from the page (INVOICED and CLOSED come from billing). */
    static List<RepairOrderStatus> nextStatuses(RepairOrder order) {
        return Arrays.stream(RepairOrderStatus.values())
                .filter(order.getStatus()::canTransitionTo)
                .filter(status -> status != RepairOrderStatus.INVOICED && status != RepairOrderStatus.CLOSED)
                .toList();
    }

    private void requireSignedIn() {
        accessPolicy.requireCurrentUser();
    }

    /** Suggested start for a new appointment: the next full hour (today) or 09:00 (another day). */
    private LocalDateTime nextFullHour(LocalDate day) {
        LocalDateTime now = LocalDateTime.now(clock);
        if (day.isAfter(now.toLocalDate())) {
            return day.atTime(9, 0);
        }
        return now.truncatedTo(ChronoUnit.HOURS).plusHours(1);
    }
}

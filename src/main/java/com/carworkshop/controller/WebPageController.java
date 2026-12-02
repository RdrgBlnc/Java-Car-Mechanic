package com.carworkshop.controller;

import com.carworkshop.model.Customer;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.service.AppointmentService;
import com.carworkshop.service.CostService;
import com.carworkshop.service.CustomerService;
import com.carworkshop.service.InvoiceService;
import com.carworkshop.service.MechanicService;
import com.carworkshop.service.PartUsageService;
import com.carworkshop.service.QuoteService;
import com.carworkshop.service.RepairOrderService;
import com.carworkshop.service.SparePartService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;

import java.time.Clock;
import java.time.LocalDate;

/**
 * Read-only web pages (Thymeleaf), linked from the navigation bar of every page.
 * They only call the services' read methods, so no user header is needed; every change is still made
 * through the REST API (/api/...), where roles are checked.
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
    private final Clock clock;

    public WebPageController(CustomerService customerService, AppointmentService appointmentService,
                             MechanicService mechanicService, RepairOrderService repairOrderService,
                             PartUsageService partUsageService, CostService costService, QuoteService quoteService,
                             InvoiceService invoiceService, SparePartService sparePartService, Clock clock) {
        this.customerService = customerService;
        this.appointmentService = appointmentService;
        this.mechanicService = mechanicService;
        this.repairOrderService = repairOrderService;
        this.partUsageService = partUsageService;
        this.costService = costService;
        this.quoteService = quoteService;
        this.invoiceService = invoiceService;
        this.sparePartService = sparePartService;
        this.clock = clock;
    }

    @GetMapping("/customers")
    public String customers(@RequestParam(required = false) String search, Model model) {
        model.addAttribute("search", search);
        model.addAttribute("customers", customerService.searchCustomers(search));
        return "customers";
    }

    @GetMapping("/customers/{code}")
    public String customer(@PathVariable String code, Model model) {
        Customer customer = customerService.getCustomer(code);
        model.addAttribute("customer", customer);
        model.addAttribute("appointments", appointmentService.getAppointmentsForCustomer(code));
        model.addAttribute("orders", repairOrderService.findOrders(null, code, null, null));
        return "customer";
    }

    @GetMapping("/appointments")
    public String appointments(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                               @RequestParam(required = false) String mechanic, Model model) {
        LocalDate day = date != null ? date : LocalDate.now(clock);
        model.addAttribute("date", day);
        model.addAttribute("previousDay", day.minusDays(1));
        model.addAttribute("nextDay", day.plusDays(1));
        model.addAttribute("mechanic", mechanic);
        model.addAttribute("mechanics", mechanicService.listActiveMechanics(null));
        model.addAttribute("appointments", appointmentService.getAppointmentsForDay(day, mechanic));
        return "appointments";
    }

    @GetMapping("/mechanics")
    public String mechanics(Model model) {
        model.addAttribute("mechanics", mechanicService.listActiveMechanics(null));
        return "mechanics";
    }

    /** Active orders by default; ?status=CLOSED etc. for one status. */
    @GetMapping("/repair-orders")
    public String repairOrders(@RequestParam(required = false) RepairOrderStatus status, Model model) {
        model.addAttribute("status", status);
        model.addAttribute("statuses", RepairOrderStatus.values());
        model.addAttribute("orders", repairOrderService.findOrders(null, null, null, status));
        return "repair-orders";
    }

    @GetMapping("/repair-orders/{code}")
    public String repairOrder(@PathVariable String code, Model model) {
        RepairOrder order = repairOrderService.getOrder(code);
        model.addAttribute("order", order);
        model.addAttribute("parts", partUsageService.listForOrder(code));
        model.addAttribute("costs", costService.summarize(order));
        model.addAttribute("quotes", quoteService.listForOrder(code));
        model.addAttribute("invoice", invoiceService.findInvoiceForOrder(order).orElse(null));
        return "repair-order";
    }

    @GetMapping("/parts")
    public String parts(@RequestParam(required = false) String search,
                        @RequestParam(defaultValue = "false") boolean lowStock, Model model) {
        model.addAttribute("search", search);
        model.addAttribute("lowStock", lowStock);
        model.addAttribute("parts", sparePartService.listParts(search, lowStock));
        return "parts";
    }

    @GetMapping("/invoices")
    public String invoices(@RequestParam(defaultValue = "false") boolean outstanding, Model model) {
        model.addAttribute("outstanding", outstanding);
        model.addAttribute("invoices", invoiceService.listInvoices(outstanding));
        return "invoices";
    }
}

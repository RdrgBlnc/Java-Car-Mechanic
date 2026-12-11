package com.carworkshop.service;

import com.carworkshop.model.Appointment;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.repository.CustomerRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * C6 (bonus): read-only data for the administration dashboard (Appendix H of the brief).
 * It only reads through the other services, and turns entities into plain rows so the page
 * does not depend on lazy loading. Nothing here changes data.
 */
@Service
@Transactional(readOnly = true)
public class DashboardService {

    static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    public record OrderRow(String code, String plate, String customer, String status, String openedAt) {
    }

    public record AppointmentRow(String time, String customer, String plate, String mechanic, String type,
                                 String status) {
    }

    public record PartRow(String code, String name, int available, int reorderLevel) {
    }

    public record InvoiceRow(String code, String orderCode, String customer, BigDecimal total,
                             BigDecimal outstanding, String status) {
    }

    public record DashboardView(LocalDate date, long registeredCustomers, List<OrderRow> activeOrders,
                                List<AppointmentRow> todaysAppointments, List<PartRow> lowStockParts,
                                List<InvoiceRow> outstandingInvoices, BigDecimal outstandingTotal) {
    }

    private final RepairOrderService repairOrderService;
    private final AppointmentService appointmentService;
    private final SparePartService sparePartService;
    private final InvoiceService invoiceService;
    private final CustomerRepository customerRepository;
    private final AccessPolicy accessPolicy;
    private final Clock clock;

    public DashboardService(RepairOrderService repairOrderService, AppointmentService appointmentService,
                            SparePartService sparePartService, InvoiceService invoiceService,
                            CustomerRepository customerRepository, AccessPolicy accessPolicy, Clock clock) {
        this.repairOrderService = repairOrderService;
        this.appointmentService = appointmentService;
        this.sparePartService = sparePartService;
        this.invoiceService = invoiceService;
        this.customerRepository = customerRepository;
        this.accessPolicy = accessPolicy;
        this.clock = clock;
    }

    public DashboardView build() {
        accessPolicy.requireCurrentUser();
        LocalDate today = LocalDate.now(clock);
        List<OrderRow> orders = repairOrderService.findOrders(null, null, null, null).stream()
                .map(DashboardService::toRow).toList();
        List<AppointmentRow> appointments = appointmentService.getAppointmentsForDay(today, null).stream()
                .map(DashboardService::toRow).toList();
        List<PartRow> lowStock = sparePartService.listParts(null, true).stream()
                .map(DashboardService::toRow).toList();
        List<InvoiceRow> invoices = invoiceService.listInvoices(true).stream()
                .map(DashboardService::toRow).toList();
        BigDecimal outstandingTotal = invoices.stream()
                .map(InvoiceRow::outstanding)
                .reduce(CostCalculator.ZERO, BigDecimal::add);
        return new DashboardView(today, customerRepository.count(), orders, appointments, lowStock, invoices,
                outstandingTotal);
    }

    static OrderRow toRow(RepairOrder order) {
        return new OrderRow(order.getCode(), order.getVehicle().getLicensePlate(),
                order.getCustomer().getFullName(), order.getStatus().name(), order.getOpenedAt().format(DATE_TIME));
    }

    static AppointmentRow toRow(Appointment appointment) {
        return new AppointmentRow(appointment.getStartTime().format(TIME), appointment.getCustomer().getFullName(),
                appointment.getVehicle().getLicensePlate(), appointment.getMechanic().getFullName(),
                appointment.getType().name(), appointment.getStatus().name());
    }

    static PartRow toRow(SparePart part) {
        return new PartRow(part.getCode(), part.getName(), part.getAvailableQuantity(), part.getReorderLevel());
    }

    static InvoiceRow toRow(Invoice invoice) {
        return new InvoiceRow(invoice.getCode(), invoice.getRepairOrder().getCode(),
                invoice.getRepairOrder().getCustomer().getFullName(), invoice.getTotalAmount(),
                invoice.getOutstandingAmount(), invoice.getStatus().name());
    }
}

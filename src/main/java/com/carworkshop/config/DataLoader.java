package com.carworkshop.config;

import com.carworkshop.model.AppUser;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.Payment;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.AppointmentStatus;
import com.carworkshop.model.enums.AppointmentType;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.AppointmentRepository;
import com.carworkshop.repository.CustomerRepository;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.repository.QuoteRepository;
import com.carworkshop.repository.RepairOrderRepository;
import com.carworkshop.repository.SparePartRepository;
import com.carworkshop.repository.VehicleRepository;
import com.carworkshop.service.AuditService;
import com.carworkshop.service.CostCalculator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Map;

/**
 * Demo data loaded at start-up (step D5). Invented data only.
 *
 * <ul>
 *   <li><b>Users</b> ({@code workshop.seed-users}, on by default): one per role for the {@code X-User-Id}
 *       header: admin1, reception1, finance1, parts1, engine1, body1, electric1.</li>
 *   <li><b>Workshop data</b> ({@code workshop.demo-data}, on by default): customer John Smith (CUS-0001)
 *       with two cars, Mary Jones with one; mechanics Michael Brown (engine), Sara Lopez (bodywork) and
 *       Ivan Ruiz (electrical), linked to their users; 11 spare parts (two below their reorder level);
 *       appointments today and tomorrow; and two repair orders with an engine and a bodywork job:
 *       <ul>
 *         <li>RO-1001 (John's Seat, IN_PROGRESS): quote QUO-0001 approved, parts reserved, 1.5 h logged.
 *             For the demo: take the lock, log hours, use parts, complete, invoice, pay.</li>
 *         <li>RO-1002 (John's Toyota, INVOICED): 3 h engine + 1 h bodywork = 175.00 labour + 107.50 parts
 *             = 282.50 invoiced (INV-0001), 200.00 paid, 82.50 outstanding (Appendix E); mechanic pay at
 *             60% = 105.00, split 78.75 / 26.25 by hours (Appendix F).</li>
 *       </ul></li>
 * </ul>
 *
 * The services check the current user's role, and there is no user at start-up, so this class uses the
 * entities and repositories directly; the entities still validate every value. Safe to run more than once:
 * users are created only when missing, and the workshop data only when there are no customers yet.
 * The database is a file kept between runs, so the workshop data is loaded on the first start only.
 * Switch it off with {@code workshop.demo-data=false} (e.g. to follow the docs/requests/*.http files
 * from an empty database).
 */
@Component
public class DataLoader implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DataLoader.class);

    /** username -> full name and role. The mechanics' users are linked to their Mechanic below. */
    static final Map<String, UserSpec> USERS = Map.of(
            "admin1", new UserSpec("Alex Admin", UserRole.ADMIN),
            "reception1", new UserSpec("Rita Reception", UserRole.RECEPTIONIST),
            "finance1", new UserSpec("Frank Finance", UserRole.FINANCE),
            "parts1", new UserSpec("Paula Parts", UserRole.PARTS_MANAGER),
            "engine1", new UserSpec("Michael Brown", UserRole.MECHANIC),
            "body1", new UserSpec("Sara Lopez", UserRole.MECHANIC),
            "electric1", new UserSpec("Ivan Ruiz", UserRole.MECHANIC));

    record UserSpec(String fullName, UserRole role) {
    }

    private final AppUserRepository users;
    private final CustomerRepository customers;
    private final VehicleRepository vehicles;
    private final MechanicRepository mechanics;
    private final SparePartRepository parts;
    private final AppointmentRepository appointments;
    private final RepairOrderRepository orders;
    private final PartUsageRepository partUsages;
    private final QuoteRepository quotes;
    private final InvoiceRepository invoices;
    private final CostCalculator calculator;
    private final AuditService auditService;
    private final Clock clock;
    private final boolean seedUsers;
    private final boolean demoData;

    public DataLoader(AppUserRepository users, CustomerRepository customers, VehicleRepository vehicles,
                      MechanicRepository mechanics, SparePartRepository parts, AppointmentRepository appointments,
                      RepairOrderRepository orders, PartUsageRepository partUsages, QuoteRepository quotes,
                      InvoiceRepository invoices, CostCalculator calculator, AuditService auditService, Clock clock,
                      @Value("${workshop.seed-users:true}") boolean seedUsers,
                      @Value("${workshop.demo-data:true}") boolean demoData) {
        this.users = users;
        this.customers = customers;
        this.vehicles = vehicles;
        this.mechanics = mechanics;
        this.parts = parts;
        this.appointments = appointments;
        this.orders = orders;
        this.partUsages = partUsages;
        this.quotes = quotes;
        this.invoices = invoices;
        this.calculator = calculator;
        this.auditService = auditService;
        this.clock = clock;
        this.seedUsers = seedUsers;
        this.demoData = demoData;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if (seedUsers || demoData) {
            int created = createUsers();
            if (created > 0) {
                log.info("Created {} demo user(s) for the X-User-Id header", created);
            }
        }
        if (!demoData) {
            return;
        }
        if (customers.count() > 0) {
            log.info("Demo data skipped: the database already has customers");
            return;
        }
        loadWorkshop();
        log.info("Demo data loaded: John Smith (CUS-0001) with 2 cars, 3 mechanics, {} parts, RO-1001 in progress, "
                + "RO-1002 invoiced with 82.50 outstanding", parts.count());
    }

    private int createUsers() {
        int created = 0;
        for (String username : List.of("admin1", "reception1", "finance1", "parts1", "engine1", "body1", "electric1")) {
            if (!users.existsByUsername(username)) {
                UserSpec spec = USERS.get(username);
                users.save(new AppUser(username, spec.fullName(), spec.role()));
                created++;
            }
        }
        return created;
    }

    private void loadWorkshop() {
        LocalDateTime now = LocalDateTime.now(clock).truncatedTo(ChronoUnit.MINUTES);
        LocalDate today = now.toLocalDate();

        // ---------- Customers and vehicles (F1) ----------
        Customer john = customer("John", "Smith", "+34 600 000 000", "john@example.com", "Madrid, Spain", today);
        Vehicle seat = vehicle(john, "1234ABC", "Seat", "Leon", 2018, 84_500);
        Vehicle toyota = vehicle(john, "5678DEF", "Toyota", "Corolla", 2020, 41_200);
        Customer mary = customer("Mary", "Jones", "+34 611 111 111", "mary@example.com", "Getafe, Spain", today);
        Vehicle renault = vehicle(mary, "9012GHJ", "Renault", "Clio", 2016, 120_300);

        // ---------- Mechanics, linked to their users ----------
        Mechanic brown = mechanic("Michael", "Brown", Specialty.ENGINE, "45.00", "engine1");
        Mechanic lopez = mechanic("Sara", "Lopez", Specialty.BODYWORK, "40.00", "body1");
        Mechanic ruiz = mechanic("Ivan", "Ruiz", Specialty.ELECTRICAL, "42.00", "electric1");

        // ---------- Spare parts (F5); timing belt kit and H7 bulb are below their reorder level ----------
        SparePart pads = part("BP-100", "Brake pads (front)", "24.90", 10, 2);
        SparePart discs = part("BD-200", "Brake disc (front)", "39.50", 6, 2);
        SparePart oilFilter = part("OF-300", "Oil filter", "9.90", 15, 4);
        SparePart oil = part("EO-530", "Engine oil 5W-30 (1 L)", "8.50", 40, 10);
        part("AF-400", "Air filter", "14.20", 8, 3);
        SparePart plugs = part("SP-500", "Spark plug", "7.80", 24, 8);
        part("TB-600", "Timing belt kit", "129.00", 1, 2);
        SparePart paint = part("PT-700", "Touch-up paint (silver)", "18.60", 5, 2);
        SparePart mirror = part("MC-800", "Wing mirror cover (left)", "32.40", 3, 1);
        part("HB-900", "Headlight bulb H7", "6.95", 2, 4);
        part("BT-170", "Battery 70 Ah", "98.00", 4, 2);

        // ---------- Appointments (F3): today and tomorrow, so the dashboard and reminders show them ----------
        Appointment seatVisit = appointment(john, seat, brown, today.atTime(9, 0), 60, AppointmentType.REPAIR,
                "Grinding noise when braking; dent in rear bumper", AppointmentStatus.CONFIRMED);
        appointment(mary, renault, ruiz, today.atTime(11, 30), 45, AppointmentType.DIAGNOSIS,
                "Car does not start in the morning", AppointmentStatus.CONFIRMED);
        appointment(john, toyota, lopez, today.plusDays(1).atTime(10, 0), 30, AppointmentType.INSPECTION,
                "Check paint after mirror replacement", AppointmentStatus.PENDING);

        // ---------- RO-1001: Seat, IN_PROGRESS, engine + bodywork jobs ----------
        RepairOrder inProgress = new RepairOrder(seat, "Grinding noise when braking and dent in rear bumper",
                now, "reception1");
        inProgress.linkAppointment(seatVisit);
        EngineJob brakes = job(inProgress, new EngineJob("Replace front brake pads and discs",
                new BigDecimal("2.00"), "Brakes"), brown);
        BodyworkJob bumper = job(inProgress, new BodyworkJob("Repair dent on rear bumper",
                new BigDecimal("3.00"), "Rear bumper", true), lopez);
        save(inProgress);
        List<PartUsage> inProgressParts = List.of(
                usage(brakes, pads, 1, now), usage(brakes, discs, 2, now), usage(bumper, paint, 1, now));
        approveQuote(inProgress, inProgressParts, now);
        inProgress.changeStatus(RepairOrderStatus.IN_PROGRESS, now);
        brakes.logWork(brown, new BigDecimal("1.50"), today, "Old pads removed, discs scored", now, "engine1");

        // ---------- RO-1002: Toyota, completed and INVOICED, partly paid ----------
        RepairOrder invoiced = new RepairOrder(toyota, "Oil service due; left wing mirror cover broken",
                now, "reception1");
        EngineJob service = job(invoiced, new EngineJob("Oil service and spark plugs",
                new BigDecimal("3.00"), "Engine oil system"), brown);
        BodyworkJob mirrorJob = job(invoiced, new BodyworkJob("Replace left wing mirror cover",
                new BigDecimal("1.00"), "Left wing mirror", false), lopez);
        save(invoiced);
        List<PartUsage> invoicedParts = List.of(usage(service, oil, 4, now), usage(service, oilFilter, 1, now),
                usage(service, plugs, 4, now), usage(mirrorJob, mirror, 1, now));
        approveQuote(invoiced, invoicedParts, now);
        invoiced.changeStatus(RepairOrderStatus.IN_PROGRESS, now);
        service.logWork(brown, new BigDecimal("3.00"), today, null, now, "engine1");
        mirrorJob.logWork(lopez, new BigDecimal("1.00"), today, null, now, "body1");
        invoicedParts.forEach(usage -> usage.consume(now));
        service.markCompleted();
        mirrorJob.markCompleted();
        invoiced.changeStatus(RepairOrderStatus.COMPLETED, now);
        invoiceAndPay(invoiced, invoicedParts, new BigDecimal("200.00"), now);
    }

    // ---------- Builders: save, then give the business code from the database ID ----------

    private Customer customer(String first, String last, String phone, String email, String address, LocalDate since) {
        Customer customer = customers.save(new Customer(first, last, phone, email, address, since));
        customer.assignCode(BusinessCode.CUSTOMER.format(customer.getId()));
        return customer;
    }

    private Vehicle vehicle(Customer owner, String plate, String brand, String model, int year, int km) {
        Vehicle vehicle = vehicles.save(new Vehicle(owner, plate, brand, model, year, km, null));
        vehicle.assignCode(BusinessCode.VEHICLE.format(vehicle.getId()));
        return vehicle;
    }

    private Mechanic mechanic(String first, String last, Specialty specialty, String rate, String username) {
        Mechanic mechanic = mechanics.save(new Mechanic(first, last, specialty, new BigDecimal(rate)));
        mechanic.assignCode(BusinessCode.MECHANIC.format(mechanic.getId()));
        mechanic.linkUser(users.findByUsername(username).orElseThrow());
        return mechanic;
    }

    private SparePart part(String number, String name, String price, int stock, int reorderLevel) {
        SparePart part = parts.save(new SparePart(number, name, new BigDecimal(price), stock, reorderLevel));
        part.assignCode(BusinessCode.SPARE_PART.format(part.getId()));
        return part;
    }

    private Appointment appointment(Customer customer, Vehicle vehicle, Mechanic mechanic, LocalDateTime start,
                                    int minutes, AppointmentType type, String notes, AppointmentStatus status) {
        Appointment appointment = appointments.save(
                new Appointment(customer, vehicle, mechanic, start, minutes, type, notes));
        appointment.assignCode(BusinessCode.APPOINTMENT.format(appointment.getId()));
        if (status != AppointmentStatus.PENDING) {
            appointment.changeStatus(status);
        }
        return appointment;
    }

    /** Saved once, after its jobs were added, so the jobs are saved with it (cascade). */
    private void save(RepairOrder order) {
        orders.save(order);
        order.assignCode(BusinessCode.REPAIR_ORDER.format(order.getId()));
        auditService.recordCreation("RepairOrder", order.getCode(), "reception1");
    }

    private static <J extends RepairJob> J job(RepairOrder order, J job, Mechanic mechanic) {
        order.addJob(job);
        job.assignMechanic(mechanic);
        return job;
    }

    private PartUsage usage(RepairJob job, SparePart part, int quantity, LocalDateTime now) {
        return partUsages.save(new PartUsage(job, part, quantity, now, "parts1"));
    }

    /** Quote = estimated labour + planned parts, sent and approved; the parts are reserved (as QuoteService does). */
    private void approveQuote(RepairOrder order, List<PartUsage> usages, LocalDateTime now) {
        Quote quote = quotes.save(new Quote(order, calculator.estimatedLabour(order),
                calculator.estimatedParts(usages), now, "reception1"));
        quote.assignCode(BusinessCode.QUOTE.format(quote.getId()));
        auditService.recordCreation("Quote", quote.getCode(), "reception1");
        quote.send(now);
        order.changeStatus(RepairOrderStatus.QUOTED, now);
        quote.approve(now, "reception1");
        auditService.record("Quote", quote.getCode(), AuditAction.APPROVED, "status", "SENT", "APPROVED", "reception1");
        order.changeStatus(RepairOrderStatus.APPROVED, now);
        usages.forEach(usage -> usage.reserve(now));
    }

    /** Invoice of the actual costs and one payment (as InvoiceService and PaymentService do). */
    private void invoiceAndPay(RepairOrder order, List<PartUsage> usages, BigDecimal paid, LocalDateTime now) {
        Quote quote = quotes.findByRepairOrder_IdOrderByIdDesc(order.getId()).get(0);
        Invoice invoice = invoices.save(new Invoice(order, quote, calculator.actualLabour(order),
                calculator.actualParts(usages), false, now, "finance1"));
        invoice.assignCode(BusinessCode.INVOICE.format(invoice.getId()));
        auditService.recordCreation("Invoice", invoice.getCode(), "finance1");
        order.changeStatus(RepairOrderStatus.INVOICED, now);
        auditService.recordStatusChange("RepairOrder", order.getCode(), RepairOrderStatus.COMPLETED,
                RepairOrderStatus.INVOICED, "finance1");

        invoice.registerPayment(paid, PaymentMethod.CARD, null, now, "finance1");
        invoices.saveAndFlush(invoice);
        for (Payment payment : invoice.getPayments()) {
            payment.assignCode(BusinessCode.PAYMENT.format(payment.getId()));
            auditService.recordCreation("Payment", payment.getCode(), "finance1");
        }
    }
}

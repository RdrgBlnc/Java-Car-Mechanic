package com.carworkshop.testdata;

import com.carworkshop.dto.request.AppointmentRequest;
import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.dto.request.VehicleRequest;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.ElectricalJob;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.PaymentRuleSetting;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RecordLock;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.WorkLog;
import com.carworkshop.model.enums.AppointmentType;
import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import org.mockito.stubbing.Answer;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;

/**
 * Ready-made test objects for everyone's unit tests.
 * Add builders for your own entities here (RepairOrder, SparePart, Quote...).
 *
 * "Now" in tests is always NOW (1 Dec 2026, 09:00), via fixedClock().
 */
public final class TestData {

    public static final ZoneId ZONE = ZoneId.of("Europe/Madrid");
    public static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 9, 0);

    private TestData() {
    }

    public static Clock fixedClock() {
        return Clock.fixed(NOW.atZone(ZONE).toInstant(), ZONE);
    }

    /** Sets the database ID, as if JPA had saved the entity. */
    public static <T> T withId(T entity, long id) {
        ReflectionTestUtils.setField(entity, "id", id);
        return entity;
    }

    /**
     * For mocked repositories: when(repo.save(any())).thenAnswer(TestData.saveWithId(7L))
     * returns the same object with ID 7, like a real save.
     */
    public static Answer<Object> saveWithId(long id) {
        return invocation -> withId(invocation.getArgument(0), id);
    }

    // ---------- Customers and vehicles ----------

    /** John Smith, CUS-0001. */
    public static Customer customer() {
        return customer(1L, "John", "Smith", "john@example.com");
    }

    public static Customer customer(long id, String firstName, String lastName, String email) {
        Customer customer = withId(new Customer(firstName, lastName, "+34 600 000 000", email,
                "Madrid, Spain", NOW.toLocalDate()), id);
        customer.assignCode(BusinessCode.CUSTOMER.format(id));
        return customer;
    }

    /** Seat Leon 1234ABC, VEH-0001, 85,000 km. */
    public static Vehicle vehicle(Customer owner) {
        return vehicle(1L, owner, "1234ABC");
    }

    public static Vehicle vehicle(long id, Customer owner, String licensePlate) {
        Vehicle vehicle = withId(new Vehicle(owner, licensePlate, "Seat", "Leon", 2019, 85_000, null), id);
        vehicle.assignCode(BusinessCode.VEHICLE.format(id));
        return vehicle;
    }

    // ---------- Mechanics and users ----------

    /** Carlos Garcia, MEC-001, 45.00 EUR/hour. */
    public static Mechanic mechanic(Specialty specialty) {
        return mechanic(1L, specialty);
    }

    public static Mechanic mechanic(long id, Specialty specialty) {
        Mechanic mechanic = withId(new Mechanic("Carlos", "Garcia", specialty, new BigDecimal("45.00")), id);
        mechanic.assignCode(BusinessCode.MECHANIC.format(id));
        return mechanic;
    }

    public static AppUser user(String username, UserRole role) {
        return new AppUser(username, "Test " + role, role);
    }

    // ---------- Appointments ----------

    public static Appointment appointment(long id, Customer customer, Vehicle vehicle, Mechanic mechanic,
                                          LocalDateTime start, int durationMinutes) {
        Appointment appointment = withId(new Appointment(customer, vehicle, mechanic, start, durationMinutes,
                AppointmentType.REPAIR, null), id);
        appointment.assignCode(BusinessCode.APPOINTMENT.format(id));
        return appointment;
    }

    // ---------- Repair orders, jobs and work logs (Person B) ----------

    /** RO-1001 for the given vehicle, OPEN, opened at NOW by "reception1". */
    public static RepairOrder repairOrder(Vehicle vehicle) {
        return repairOrder(1L, vehicle);
    }

    public static RepairOrder repairOrder(long id, Vehicle vehicle) {
        RepairOrder order = withId(new RepairOrder(vehicle, "Noise when braking", NOW, "reception1"), id);
        order.assignCode(BusinessCode.REPAIR_ORDER.format(id));
        return order;
    }

    /** Moves an OPEN order to IN_PROGRESS (OPEN -> QUOTED -> APPROVED -> IN_PROGRESS) so hours can be logged. */
    public static RepairOrder startWork(RepairOrder order) {
        order.changeStatus(RepairOrderStatus.QUOTED, NOW);
        order.changeStatus(RepairOrderStatus.APPROVED, NOW);
        order.changeStatus(RepairOrderStatus.IN_PROGRESS, NOW);
        return order;
    }

    /** Engine job, 2.00 estimated hours. Not attached to an order yet: use order.addJob(...). */
    public static EngineJob engineJob() {
        return new EngineJob("Replace brake pads", new BigDecimal("2.00"), "Brakes");
    }

    public static BodyworkJob bodyworkJob() {
        return new BodyworkJob("Repair dent on rear bumper", new BigDecimal("3.00"), "Rear bumper", true);
    }

    public static ElectricalJob electricalJob() {
        return new ElectricalJob("Replace battery", new BigDecimal("1.00"), "Starter circuit", "P0562");
    }

    /** Adds the job to the order with the given ID (as if saved). */
    public static <J extends RepairJob> J addJob(RepairOrder order, J job, long jobId) {
        order.addJob(withId(job, jobId));
        return job;
    }

    /** Logs hours worked today (NOW) by the mechanic, who must already be assigned to the job. */
    public static WorkLog logHours(RepairJob job, Mechanic mechanic, String hours) {
        return job.logWork(mechanic, new BigDecimal(hours), NOW.toLocalDate(), null, NOW, "mechanic1");
    }

    // ---------- Locks ----------

    /** A 15-minute lock on the order, taken at {@code acquiredAt}. */
    public static RecordLock lock(String recordId, String username, LocalDateTime acquiredAt) {
        return new RecordLock("RepairOrder", recordId, username, acquiredAt, RecordLock.DEFAULT_TIMEOUT);
    }

    // ---------- Spare parts, quotes and invoices (Person C) ----------

    /** PRT-0001 "Brake pads (front)", 12.50 EUR, 10 in stock, reorder level 2. */
    public static SparePart sparePart() {
        return sparePart(1L, "BP-100", "Brake pads (front)", "12.50", 10, 2);
    }

    public static SparePart sparePart(long id, String partNumber, String name, String unitPrice,
                                      int stock, int reorderLevel) {
        SparePart part = withId(new SparePart(partNumber, name, new BigDecimal(unitPrice), stock, reorderLevel), id);
        part.assignCode(BusinessCode.SPARE_PART.format(id));
        return part;
    }

    /** A PLANNED part line, added at NOW by "parts1". Call reserve(NOW) / consume(NOW) to move it on. */
    public static PartUsage partUsage(long id, RepairJob job, SparePart part, int quantity) {
        return withId(new PartUsage(job, part, quantity, NOW, "parts1"), id);
    }

    /** A DRAFT quote QUO-000{id} with the given amounts. */
    public static Quote quote(long id, RepairOrder order, String labour, String parts) {
        Quote quote = withId(new Quote(order, new BigDecimal(labour), new BigDecimal(parts), NOW, "reception1"), id);
        quote.assignCode(BusinessCode.QUOTE.format(id));
        return quote;
    }

    /** A quote that was sent and approved by the customer. */
    public static Quote approvedQuote(long id, RepairOrder order, String labour, String parts) {
        Quote quote = quote(id, order, labour, parts);
        quote.send(NOW);
        quote.approve(NOW, "reception1");
        return quote;
    }

    /** An invoice INV-000{id} with the given actual amounts, compared with the given quote. */
    public static Invoice invoice(long id, RepairOrder order, Quote quote, String labour, String parts) {
        Invoice invoice = withId(new Invoice(order, quote, new BigDecimal(labour), new BigDecimal(parts),
                false, NOW, "finance1"), id);
        invoice.assignCode(BusinessCode.INVOICE.format(id));
        return invoice;
    }

    // ---------- Mechanic pay (Person D) ----------

    /** Marks every job finished and the order COMPLETED at NOW (the order must be IN_PROGRESS with hours). */
    public static RepairOrder finishWork(RepairOrder order) {
        order.getJobs().forEach(RepairJob::markCompleted);
        order.changeStatus(RepairOrderStatus.COMPLETED, NOW);
        return order;
    }

    /** A saved payment rule setting, changed at NOW by "finance1". */
    public static PaymentRuleSetting paymentRule(PaymentRuleType type, String value) {
        return withId(new PaymentRuleSetting(type, new BigDecimal(value), NOW, "finance1"), 1L);
    }

    // ---------- Request DTOs ----------

    public static CustomerRequest customerRequest() {
        return new CustomerRequest("John", "Smith", "+34 600 000 000", "john@example.com", "Madrid, Spain", null);
    }

    public static VehicleRequest vehicleRequest(String licensePlate) {
        return new VehicleRequest(licensePlate, "Seat", "Leon", 2019, 85_000, null);
    }

    /** For CUS-0001, VEH-0001 and MEC-001. */
    public static AppointmentRequest appointmentRequest(LocalDateTime start, int durationMinutes) {
        return new AppointmentRequest("CUS-0001", "VEH-0001", "MEC-001", start, durationMinutes,
                AppointmentType.REPAIR, null);
    }
}

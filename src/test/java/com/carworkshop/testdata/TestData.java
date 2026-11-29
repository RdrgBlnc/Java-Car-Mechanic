package com.carworkshop.testdata;

import com.carworkshop.dto.request.AppointmentRequest;
import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.dto.request.VehicleRequest;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.AppointmentType;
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

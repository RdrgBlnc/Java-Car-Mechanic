package com.carworkshop.config;

import com.carworkshop.model.Invoice;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.AppointmentRepository;
import com.carworkshop.repository.AuditEntryRepository;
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
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.annotation.DirtiesContext;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * D5 demo data against the real H2 schema: the scenario, and that running it again creates nothing new.
 * Business codes come from database IDs, which a rollback does not reset, so every test gets a fresh
 * database (as the application does at start-up) and the codes used in the docs (CUS-0001, RO-1002) are exact.
 */
@DataJpaTest
@DirtiesContext(classMode = DirtiesContext.ClassMode.AFTER_EACH_TEST_METHOD)
class DataLoaderTest {

    @Autowired AppUserRepository users;
    @Autowired CustomerRepository customers;
    @Autowired VehicleRepository vehicles;
    @Autowired MechanicRepository mechanics;
    @Autowired SparePartRepository parts;
    @Autowired AppointmentRepository appointments;
    @Autowired RepairOrderRepository orders;
    @Autowired PartUsageRepository partUsages;
    @Autowired QuoteRepository quotes;
    @Autowired InvoiceRepository invoices;
    @Autowired AuditEntryRepository auditEntries;

    private DataLoader loader(boolean seedUsers, boolean demoData) {
        return new DataLoader(users, customers, vehicles, mechanics, parts, appointments, orders, partUsages,
                quotes, invoices, new CostCalculator(new BigDecimal("45.00")),
                new AuditService(auditEntries, TestData.fixedClock()), TestData.fixedClock(), seedUsers, demoData);
    }

    @Test
    void loadsOneUserPerRoleAndTheJohnSmithScenario() {
        loader(true, true).run(null);

        assertThat(users.count()).isEqualTo(7);
        assertThat(users.findAll()).extracting(u -> u.getRole()).contains(UserRole.values());
        assertThat(customers.findByCode("CUS-0001").orElseThrow().getFullName()).isEqualTo("John Smith");
        assertThat(vehicles.findAll()).filteredOn(v -> v.getCustomer().getCode().equals("CUS-0001")).hasSize(2);
        assertThat(mechanics.findAll()).extracting(Mechanic::getSpecialty).extracting(Enum::name)
                .containsExactlyInAnyOrder("ENGINE", "BODYWORK", "ELECTRICAL");
        assertThat(mechanics.findByUser_Username("engine1").orElseThrow().getCode()).isEqualTo("MEC-001");
        assertThat(parts.count()).isEqualTo(11);
        assertThat(parts.findLowStock()).extracting(SparePart::getCode).containsExactlyInAnyOrder("PRT-0007", "PRT-0010");
        LocalDate today = LocalDate.now(TestData.fixedClock());
        assertThat(appointments.findByStartTimeBetweenOrderByStartTimeAsc(
                today.atStartOfDay(), today.plusDays(1).atStartOfDay().minusNanos(1))).hasSize(2);
    }

    @Test
    void ro1001IsInProgressWithEngineAndBodyworkJobsAndReservedParts() {
        loader(true, true).run(null);

        RepairOrder order = orders.findByCode("RO-1001").orElseThrow();
        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.IN_PROGRESS);
        assertThat(order.getJobs()).extracting(job -> job.getRequiredSpecialty().name()).containsExactly("ENGINE", "BODYWORK");
        assertThat(order.getTotalHours()).isEqualByComparingTo("1.50");
        assertThat(order.getAppointment().getCode()).isEqualTo("APT-1001");
        // quote = 2 h x 45.00 + 3 h x 40.00 = 210.00 labour + 24.90 + 2 x 39.50 + 18.60 = 122.50 parts
        assertThat(quotes.findByRepairOrder_IdOrderByIdDesc(order.getId()).get(0).getTotalAmount())
                .isEqualByComparingTo("332.50");
        SparePart discs = parts.findByCode("PRT-0002").orElseThrow();
        assertThat(discs.getReservedQuantity()).isEqualTo(2);
        assertThat(discs.getAvailableQuantity()).isEqualTo(4);
    }

    @Test
    void ro1002IsInvoicedAndPartlyPaidLikeAppendixE() {
        loader(true, true).run(null);

        RepairOrder order = orders.findByCode("RO-1002").orElseThrow();
        Invoice invoice = invoices.findByRepairOrder_Id(order.getId()).orElseThrow();
        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.INVOICED);
        assertThat(order.getHoursByMechanic()).containsOnlyKeys("MEC-001", "MEC-002");
        assertThat(invoice.getLabourAmount()).isEqualByComparingTo("175.00");  // 3 h x 45.00 + 1 h x 40.00
        assertThat(invoice.getPartsAmount()).isEqualByComparingTo("107.50");
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("200.00");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("82.50");
        assertThat(invoice.getPayments()).extracting(p -> p.getCode()).containsExactly("PAY-0001");
        assertThat(parts.findByCode("PRT-0004").orElseThrow().getStockQuantity()).isEqualTo(36); // 4 L of oil used
        assertThat(auditEntries.findByEntityTypeAndEntityIdOrderByPerformedAtDesc("Invoice", invoice.getCode()))
                .isNotEmpty();
    }

    @Test
    void runningAgainCreatesNoDuplicates() {
        loader(true, true).run(null);
        long auditBefore = auditEntries.count();

        loader(true, true).run(null);

        assertThat(users.count()).isEqualTo(7);
        assertThat(customers.count()).isEqualTo(2);
        assertThat(orders.count()).isEqualTo(2);
        assertThat(parts.count()).isEqualTo(11);
        assertThat(auditEntries.count()).isEqualTo(auditBefore);
    }

    @Test
    void demoDataOff_createsOnlyTheUsers() {
        loader(true, false).run(null);

        assertThat(users.count()).isEqualTo(7);
        assertThat(customers.count()).isZero();
        assertThat(parts.count()).isZero();
    }

    @Test
    void bothOff_createsNothing() {
        loader(false, false).run(null);

        assertThat(users.count()).isZero();
        assertThat(customers.count()).isZero();
    }

    @Test
    void demoDataNeedsTheUsers_soTheyAreCreatedEvenWithSeedUsersOff() {
        loader(false, true).run(null);

        assertThat(users.count()).isEqualTo(7);
        assertThat(mechanics.findByUser_Username("body1")).isPresent();
        assertThat(orders.count()).isEqualTo(2);
    }
}

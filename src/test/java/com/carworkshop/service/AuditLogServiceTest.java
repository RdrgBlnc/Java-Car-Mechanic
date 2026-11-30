package com.carworkshop.service;

import com.carworkshop.dto.response.AuditEntryResponse;
import com.carworkshop.dto.response.AuditLogResponse;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.RepairOrderNotFoundException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AuditEntry;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Payment;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AuditEntryRepository;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.QuoteRepository;
import com.carworkshop.service.AuditLogService.AuditQuery;
import com.carworkshop.testdata.TestAccess;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * F9 audit log view against the real H2 table, so the filters (JPA Specifications) are really executed.
 * Order, quote, invoice and payment lookups are mocked.
 */
@DataJpaTest
class AuditLogServiceTest {

    @Autowired
    private AuditEntryRepository auditEntryRepository;

    private final RepairOrderService repairOrderService = mock(RepairOrderService.class);
    private final QuoteRepository quoteRepository = mock(QuoteRepository.class);
    private final InvoiceRepository invoiceRepository = mock(InvoiceRepository.class);
    private final TestAccess access = new TestAccess();
    private AuditLogService service;

    @BeforeEach
    void setUp() {
        service = new AuditLogService(auditEntryRepository, repairOrderService, quoteRepository,
                invoiceRepository, access.policy());
        access.actAs("admin1", UserRole.ADMIN);

        // RO-1001 with quote QUO-0001, invoice INV-0001 and payment PAY-0001
        RepairOrder order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        Quote quote = TestData.quote(1L, order, "90.00", "25.00");
        Invoice invoice = TestData.invoice(1L, order, quote, "90.00", "25.00");
        Payment payment = invoice.registerPayment(new BigDecimal("50.00"), PaymentMethod.CARD, null, NOW, "finance1");
        payment.assignCode("PAY-0001");
        when(repairOrderService.getOrder("RO-1001")).thenReturn(order);
        when(repairOrderService.getOrder("RO-9999")).thenThrow(new RepairOrderNotFoundException("RO-9999"));
        when(quoteRepository.findByRepairOrder_IdOrderByIdDesc(1L)).thenReturn(List.of(quote));
        when(invoiceRepository.findByRepairOrder_Id(1L)).thenReturn(Optional.of(invoice));

        // Everything about RO-1001 (6 entries)
        save("RepairOrder", "RO-1001", AuditAction.CREATED, "reception1", day(1, 9));
        save("RepairJob", "RO-1001/JOB-5", AuditAction.UPDATED, "engine1", day(1, 10));
        save("Quote", "QUO-0001", AuditAction.APPROVED, "reception1", day(2, 9));
        save("RecordLock", "RepairJob:RO-1001/JOB-5", AuditAction.DELETED, "admin1", day(2, 11));
        save("Invoice", "INV-0001", AuditAction.CREATED, "finance1", day(3, 9));
        save("Payment", "PAY-0001", AuditAction.CREATED, "finance1", day(3, 10));
        // Not about RO-1001 (4 entries)
        save("RepairOrder", "RO-1002", AuditAction.CREATED, "reception1", day(2, 12));
        save("RepairJob", "RO-1002/JOB-9", AuditAction.UPDATED, "engine1", day(2, 13));
        save("Mechanic", "MEC-001", AuditAction.UPDATED, "finance1", LocalDateTime.of(2026, 11, 30, 18, 0));
        save("Customer", "CUS-0001", AuditAction.UPDATED, "reception1", day(5, 9));
    }

    private static LocalDateTime day(int dayOfDecember, int hour) {
        return LocalDateTime.of(2026, 12, dayOfDecember, hour, 0);
    }

    private void save(String type, String id, AuditAction action, String user, LocalDateTime at) {
        auditEntryRepository.save(new AuditEntry(type, id, action, "field", "old", "new", user, at));
    }

    private static AuditQuery query() {
        return new AuditQuery(null, null, null, null, null, null, null);
    }

    private static List<String> ids(AuditLogResponse response) {
        return response.entries().stream().map(AuditEntryResponse::entityId).toList();
    }

    @Test
    void byOrder_returnsTheOrderItsJobsQuotesInvoicePaymentsAndLocks_newestFirst() {
        AuditLogResponse log = service.search(new AuditQuery("ro-1001", null, null, null, null, null, null));

        assertThat(ids(log)).containsExactly("PAY-0001", "INV-0001", "RepairJob:RO-1001/JOB-5",
                "QUO-0001", "RO-1001/JOB-5", "RO-1001");
        assertThat(log.totalMatches()).isEqualTo(6);
    }

    @Test
    void byUser_ignoresCase() {
        AuditLogResponse log = service.search(new AuditQuery(null, " FINANCE1 ", null, null, null, null, null));

        assertThat(ids(log)).containsExactly("PAY-0001", "INV-0001", "MEC-001");
    }

    @Test
    void byDate_includesBothDays() {
        AuditLogResponse log = service.search(new AuditQuery(null, null,
                LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 3), null, null, null));

        assertThat(ids(log)).containsExactly("PAY-0001", "INV-0001", "RO-1002/JOB-9", "RO-1002",
                "RepairJob:RO-1001/JOB-5", "QUO-0001");
    }

    @Test
    void filtersAreCombined_orderAndUser() {
        AuditLogResponse log = service.search(new AuditQuery("RO-1001", "reception1", null, null, null, null, null));

        assertThat(ids(log)).containsExactly("QUO-0001", "RO-1001");
    }

    @Test
    void byOneRecord_entityTypeAndId() {
        AuditLogResponse log = service.search(new AuditQuery(null, null, null, null, "mechanic", "MEC-001", null));

        assertThat(log.entries()).singleElement().satisfies(entry -> {
            assertThat(entry.performedBy()).isEqualTo("finance1");
            assertThat(entry.action()).isEqualTo(AuditAction.UPDATED);
        });
    }

    @Test
    void limit_returnsTheNewestEntriesAndCountsAllMatches() {
        AuditLogResponse log = service.search(new AuditQuery(null, null, null, null, null, null, 2));

        assertThat(ids(log)).containsExactly("CUS-0001", "PAY-0001");
        assertThat(log.totalMatches()).isEqualTo(10);
        assertThat(log.limit()).isEqualTo(2);
    }

    @Test
    void unknownOrder_isNotFound() {
        assertThatThrownBy(() -> service.search(new AuditQuery("RO-9999", null, null, null, null, null, null)))
                .isInstanceOf(RepairOrderNotFoundException.class);
    }

    @Test
    void rejectsFromDateAfterToDateAndALimitOutOfRange() {
        assertThatThrownBy(() -> service.search(new AuditQuery(null, null,
                LocalDate.of(2026, 12, 5), LocalDate.of(2026, 12, 1), null, null, null)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.search(new AuditQuery(null, null, null, null, null, null, 0)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.search(new AuditQuery(null, null, null, null, null, null, 5000)))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void onlyFinanceAndAdminCanReadTheAuditLog() {
        access.actAs("finance1", UserRole.FINANCE);
        assertThat(service.search(query()).totalMatches()).isEqualTo(10);

        access.actAs("reception1", UserRole.RECEPTIONIST);
        assertThatThrownBy(() -> service.search(query())).isInstanceOf(UnauthorizedActionException.class);
    }

    @Test
    void openEndedDateRanges_andBlankFiltersAreIgnored() {
        AuditLogResponse since = service.search(new AuditQuery(" ", "", LocalDate.of(2026, 12, 3), null, null, null, null));
        AuditLogResponse until = service.search(new AuditQuery(null, null, null, LocalDate.of(2026, 11, 30), null, null, null));

        assertThat(ids(since)).containsExactly("CUS-0001", "PAY-0001", "INV-0001");
        assertThat(ids(until)).containsExactly("MEC-001");
    }
}

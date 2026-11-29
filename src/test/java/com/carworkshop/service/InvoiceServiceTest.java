package com.carworkshop.service;

import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.exception.QuoteExceededException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.repository.QuoteRepository;
import com.carworkshop.testdata.TestAccess;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * C4 invoicing. The completed order RO-1001 has an actual cost of 115.00 EUR:
 * 2.00 h x 45.00 = 90.00 labour + 2 x 12.50 = 25.00 parts.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InvoiceServiceTest {

    @Mock InvoiceRepository invoiceRepository;
    @Mock QuoteRepository quoteRepository;
    @Mock PartUsageRepository partUsageRepository;
    @Mock RepairOrderService repairOrderService;
    @Mock AuditService auditService;

    private final TestAccess access = new TestAccess();
    private InvoiceService service;
    private RepairOrder order;

    @BeforeEach
    void setUp() {
        service = new InvoiceService(invoiceRepository, quoteRepository, partUsageRepository, repairOrderService,
                new CostCalculator(new BigDecimal("45.00")), access.policy(), auditService, TestData.fixedClock());

        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        Mechanic mechanic = TestData.mechanic(1L, Specialty.ENGINE); // 45.00 / hour
        engine.assignMechanic(mechanic);
        TestData.startWork(order);
        TestData.logHours(engine, mechanic, "2.00");
        PartUsage used = TestData.partUsage(1L, engine, TestData.sparePart(), 2);
        used.consume(NOW);
        engine.markCompleted();
        order.changeStatus(RepairOrderStatus.COMPLETED, NOW);

        when(repairOrderService.getOrder("RO-1001")).thenReturn(order);
        when(partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(1L)).thenReturn(List.of(used));
        when(invoiceRepository.save(any())).thenAnswer(TestData.saveWithId(1L));
    }

    private void givenApprovedQuote(String labour, String parts) {
        when(quoteRepository.findFirstByRepairOrder_IdAndStatus(1L, QuoteStatus.APPROVED))
                .thenReturn(Optional.of(TestData.approvedQuote(1L, order, labour, parts)));
    }

    @Test
    void invoiceWithinTheQuoteMovesTheOrderToInvoiced() {
        access.actAs("finance1", UserRole.FINANCE);
        givenApprovedQuote("100.00", "20.00"); // 120.00 quoted

        Invoice invoice = service.createInvoice("RO-1001", false);

        assertThat(invoice.getCode()).isEqualTo("INV-0001");
        assertThat(invoice.getTotalAmount()).isEqualByComparingTo("115.00");
        assertThat(invoice.getQuotedAmount()).isEqualByComparingTo("120.00");
        assertThat(invoice.isOverQuoteAccepted()).isFalse();
        verify(repairOrderService).transition(order, RepairOrderStatus.INVOICED, "finance1");
    }

    @Test
    void invoiceAboveTheQuoteIsRefusedUntilTheCustomerAccepts() {
        access.actAs("finance1", UserRole.FINANCE);
        givenApprovedQuote("80.00", "20.00"); // 100.00 quoted, 115.00 actual

        assertThatThrownBy(() -> service.createInvoice("RO-1001", false))
                .isInstanceOf(QuoteExceededException.class)
                .hasMessageContaining("115.00")
                .hasMessageContaining("100.00");
        verify(invoiceRepository, never()).save(any());
        verify(repairOrderService, never()).transition(any(), any(), any());
    }

    @Test
    void acceptedOverQuoteIsInvoicedAndTheAcceptanceIsAudited() {
        access.actAs("finance1", UserRole.FINANCE);
        givenApprovedQuote("80.00", "20.00");

        Invoice invoice = service.createInvoice("RO-1001", true);

        assertThat(invoice.isOverQuoteAccepted()).isTrue();
        assertThat(invoice.getDifferenceFromQuote()).isEqualByComparingTo("15.00");
        verify(auditService).record(eq("Invoice"), eq("INV-0001"), eq(AuditAction.APPROVED), eq("overQuote"),
                any(), any(), eq("finance1"));
    }

    @Test
    void onlyCompletedOrdersCanBeInvoiced() {
        access.actAs("finance1", UserRole.FINANCE);
        RepairOrder open = TestData.repairOrder(2L, TestData.vehicle(TestData.customer()));
        when(repairOrderService.getOrder("RO-1002")).thenReturn(open);

        assertThatThrownBy(() -> service.createInvoice("RO-1002", false))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("only COMPLETED orders");
    }

    @Test
    void anOrderIsInvoicedOnlyOnce() {
        access.actAs("finance1", UserRole.FINANCE);
        when(invoiceRepository.existsByRepairOrder_Id(1L)).thenReturn(true);

        assertThatThrownBy(() -> service.createInvoice("RO-1001", false))
                .isInstanceOf(DuplicateResourceException.class);
    }

    @Test
    void orderWithoutAnApprovedQuoteCannotBeInvoiced() {
        access.actAs("finance1", UserRole.FINANCE);
        when(quoteRepository.findFirstByRepairOrder_IdAndStatus(1L, QuoteStatus.APPROVED)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.createInvoice("RO-1001", false))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("no approved quote");
    }

    @Test
    void receptionistCannotIssueInvoices() {
        access.actAs("reception1", UserRole.RECEPTIONIST);

        assertThatThrownBy(() -> service.createInvoice("RO-1001", false))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(invoiceRepository, never()).save(any());
    }
}

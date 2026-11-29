package com.carworkshop.service;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.Quote;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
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
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** F6 quotes: amounts, life cycle and the order status changes they cause. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class QuoteServiceTest {

    @Mock QuoteRepository quoteRepository;
    @Mock PartUsageRepository partUsageRepository;
    @Mock RepairOrderService repairOrderService;
    @Mock RecordLockService lockService;
    @Mock AuditService auditService;

    private final TestAccess access = new TestAccess();
    private QuoteService service;
    private RepairOrder order;

    @BeforeEach
    void setUp() {
        service = new QuoteService(quoteRepository, partUsageRepository, repairOrderService,
                new CostCalculator(new BigDecimal("45.00")), access.policy(), lockService, auditService,
                TestData.fixedClock());
        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        var engine = TestData.addJob(order, TestData.engineJob(), 10L);   // 2.00 h, nobody assigned
        PartUsage planned = TestData.partUsage(1L, engine, TestData.sparePart(), 2); // 2 x 12.50

        when(repairOrderService.getOrder("RO-1001")).thenReturn(order);
        when(partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(1L)).thenReturn(List.of(planned));
        when(quoteRepository.findByRepairOrder_IdAndStatusIn(anyLong(), any())).thenReturn(List.of());
        when(quoteRepository.save(any())).thenAnswer(TestData.saveWithId(1L));
    }

    @Test
    void quoteIsEstimatedLabourPlusPlannedParts() {
        access.actAs("reception1", UserRole.RECEPTIONIST);

        Quote quote = service.createQuote("RO-1001", "Valid for 15 days");

        assertThat(quote.getCode()).isEqualTo("QUO-0001");
        assertThat(quote.getLabourAmount()).isEqualByComparingTo("90.00"); // 2 h x 45.00 default rate
        assertThat(quote.getPartsAmount()).isEqualByComparingTo("25.00");
        assertThat(quote.getTotalAmount()).isEqualByComparingTo("115.00");
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.DRAFT);
        verify(auditService).recordCreation("Quote", "QUO-0001", "reception1");
    }

    @Test
    void newQuoteReplacesAnOlderQuoteThatIsStillWaiting() {
        access.actAs("reception1", UserRole.RECEPTIONIST);
        Quote older = TestData.quote(7L, order, "50.00", "0.00");
        older.send(NOW);
        when(quoteRepository.findByRepairOrder_IdAndStatusIn(anyLong(), any())).thenReturn(List.of(older));

        service.createQuote("RO-1001", null);

        assertThat(older.getStatus()).isEqualTo(QuoteStatus.REJECTED);
        assertThat(older.getNotes()).contains("Replaced");
    }

    @Test
    void orderWithoutJobsCannotBeQuoted() {
        access.actAs("reception1", UserRole.RECEPTIONIST);
        RepairOrder empty = TestData.repairOrder(2L, TestData.vehicle(TestData.customer()));
        when(repairOrderService.getOrder("RO-1002")).thenReturn(empty);

        assertThatThrownBy(() -> service.createQuote("RO-1002", null))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("at least one job");
        verify(quoteRepository, never()).save(any());
    }

    @Test
    void approvingASentQuoteApprovesTheOrder() {
        access.actAs("reception1", UserRole.RECEPTIONIST);
        order.changeStatus(RepairOrderStatus.QUOTED, NOW);
        Quote quote = TestData.quote(1L, order, "90.00", "25.00");
        quote.send(NOW);
        when(quoteRepository.findByCode("QUO-0001")).thenReturn(Optional.of(quote));

        service.approve("QUO-0001");

        assertThat(quote.isApproved()).isTrue();
        verify(repairOrderService).transition(order, RepairOrderStatus.APPROVED, "reception1");
    }

    @Test
    void rejectingTheOnlyWaitingQuoteReopensTheOrder() {
        access.actAs("reception1", UserRole.RECEPTIONIST);
        order.changeStatus(RepairOrderStatus.QUOTED, NOW);
        Quote quote = TestData.quote(1L, order, "90.00", "25.00");
        quote.send(NOW);
        when(quoteRepository.findByCode("QUO-0001")).thenReturn(Optional.of(quote));

        service.reject("QUO-0001", "Too expensive");

        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.REJECTED);
        verify(repairOrderService).transition(order, RepairOrderStatus.OPEN, "reception1");
    }

    @Test
    void financeCannotRecordTheCustomersDecision() {
        access.actAs("finance1", UserRole.FINANCE);

        assertThatThrownBy(() -> service.approve("QUO-0001")).isInstanceOf(UnauthorizedActionException.class);
        verify(repairOrderService, never()).transition(any(), any(), any());
    }
}

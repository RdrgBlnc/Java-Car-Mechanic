package com.carworkshop.service;

import com.carworkshop.dto.response.MechanicPayResponse;
import com.carworkshop.dto.response.MechanicPayStatementResponse;
import com.carworkshop.dto.response.MechanicShareResponse;
import com.carworkshop.exception.InvalidPaymentRuleException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.OrderNotEligibleForPaymentException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PaymentRuleSetting;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.PaymentRuleSettingRepository;
import com.carworkshop.repository.RepairOrderRepository;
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
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/**
 * F7 mechanic pay. Default rule: 60% of the invoiced labour (Appendix F: 60% of 180.00 = 108.00).
 * Every mechanic costs 45.00 / hour, so 4 hours = 180.00 of labour.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MechanicPayServiceTest {

    @Mock RepairOrderService repairOrderService;
    @Mock RepairOrderRepository repairOrderRepository;
    @Mock InvoiceRepository invoiceRepository;
    @Mock PaymentRuleSettingRepository ruleRepository;
    @Mock AuditService auditService;

    private final TestAccess access = new TestAccess();
    private MechanicPayService service;

    private final Mechanic engineMechanic = TestData.mechanic(1L, Specialty.ENGINE);     // MEC-001
    private final Mechanic bodyworkMechanic = TestData.mechanic(2L, Specialty.BODYWORK); // MEC-002
    private Vehicle vehicle;

    @BeforeEach
    void setUp() {
        service = new MechanicPayService(repairOrderService, repairOrderRepository, invoiceRepository,
                ruleRepository, access.policy(), auditService, TestData.fixedClock(),
                PaymentRuleType.PERCENTAGE, new BigDecimal("60.00"));
        vehicle = TestData.vehicle(TestData.customer());
        when(ruleRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.empty());
        when(ruleRepository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));
        when(auditService.recordFieldChange(anyString(), anyString(), anyString(), any(), any(), anyString()))
                .thenReturn(Optional.empty());
        access.actAs("finance1", UserRole.FINANCE);
    }

    /** An order with an engine job (engine hours) and, if bodyworkHours != null, a bodywork job. Left IN_PROGRESS. */
    private RepairOrder orderWithHours(long id, String engineHours, String bodyworkHours) {
        RepairOrder order = TestData.repairOrder(id, vehicle);
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), id * 10);
        engine.assignMechanic(engineMechanic);
        BodyworkJob bodywork = null;
        if (bodyworkHours != null) {
            bodywork = TestData.addJob(order, TestData.bodyworkJob(), id * 10 + 1);
            bodywork.assignMechanic(bodyworkMechanic);
        }
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, engineHours);
        if (bodywork != null) {
            TestData.logHours(bodywork, bodyworkMechanic, bodyworkHours);
        }
        when(repairOrderService.getOrder(order.getCode())).thenReturn(order);
        return order;
    }

    /** Completes and invoices the order: labour = hours x 45.00, plus 25.00 of parts that are not paid on. */
    private RepairOrder invoice(RepairOrder order, String labour) {
        TestData.finishWork(order);
        order.changeStatus(RepairOrderStatus.INVOICED, NOW);
        var quote = TestData.approvedQuote(order.getId(), order, labour, "25.00");
        var invoice = TestData.invoice(order.getId(), order, quote, labour, "25.00");
        when(invoiceRepository.findByRepairOrder_Id(order.getId())).thenReturn(Optional.of(invoice));
        return order;
    }

    // ---------- Pay for one order ----------

    @Test
    void calculateForOrder_appliesPercentageToInvoicedLabourOnly() {
        // Arrange: 4.00 h x 45.00 = 180.00 labour (+ 25.00 parts, not paid on)
        invoice(orderWithHours(1L, "4.00", null), "180.00");

        // Act
        MechanicPayResponse pay = service.calculateForOrder("RO-1001");

        // Assert
        assertThat(pay.eligibleAmount()).isEqualByComparingTo("180.00");
        assertThat(pay.orderPay()).isEqualTo(new BigDecimal("108.00"));
        assertThat(pay.rule()).isEqualTo("60.00% of the eligible amount");
        assertThat(pay.shares()).singleElement().satisfies(share -> {
            assertThat(share.mechanicCode()).isEqualTo("MEC-001");
            assertThat(share.pay()).isEqualTo(new BigDecimal("108.00"));
        });
    }

    @Test
    void calculateForOrder_splitsSharedOrderByLoggedHours() {
        // 3.00 h engine + 1.00 h bodywork = 180.00 labour -> 108.00 pay, split 3:1
        invoice(orderWithHours(1L, "3.00", "1.00"), "180.00");

        MechanicPayResponse pay = service.calculateForOrder("RO-1001");

        assertThat(pay.totalHours()).isEqualByComparingTo("4.00");
        assertThat(pay.shares()).extracting(MechanicShareResponse::mechanicCode, MechanicShareResponse::pay)
                .containsExactly(
                        tuple("MEC-001", new BigDecimal("81.00")),
                        tuple("MEC-002", new BigDecimal("27.00")));
    }

    @Test
    void calculateForOrder_usesTheConfiguredFixedFeeRule() {
        when(ruleRepository.findFirstByOrderByIdAsc())
                .thenReturn(Optional.of(TestData.paymentRule(PaymentRuleType.FIXED_FEE, "50")));
        invoice(orderWithHours(1L, "3.00", "1.00"), "180.00");

        MechanicPayResponse pay = service.calculateForOrder("RO-1001");

        assertThat(pay.orderPay()).isEqualTo(new BigDecimal("50.00"));
        assertThat(pay.shares()).extracting(MechanicShareResponse::pay)
                .containsExactly(new BigDecimal("37.50"), new BigDecimal("12.50"));
    }

    @Test
    void calculateForOrder_closedOrderIsStillEligible() {
        RepairOrder order = invoice(orderWithHours(1L, "4.00", null), "180.00");
        order.changeStatus(RepairOrderStatus.CLOSED, NOW);

        assertThat(service.calculateForOrder("RO-1001").orderPay()).isEqualTo(new BigDecimal("108.00"));
    }

    @Test
    void calculateForOrder_rejectsOrderThatIsCompletedButNotInvoiced() {
        TestData.finishWork(orderWithHours(1L, "4.00", null));

        assertThatThrownBy(() -> service.calculateForOrder("RO-1001"))
                .isInstanceOf(OrderNotEligibleForPaymentException.class)
                .hasMessageContaining("not invoiced");
    }

    @Test
    void calculateForOrder_rejectsOrderThatIsNotCompleted() {
        orderWithHours(1L, "4.00", null); // IN_PROGRESS

        assertThatThrownBy(() -> service.calculateForOrder("RO-1001"))
                .isInstanceOf(OrderNotEligibleForPaymentException.class)
                .hasMessageContaining("IN_PROGRESS");
    }

    @Test
    void calculateForOrder_rejectsInvoicedStatusWithoutInvoice() {
        RepairOrder order = TestData.finishWork(orderWithHours(1L, "4.00", null));
        order.changeStatus(RepairOrderStatus.INVOICED, NOW);
        when(invoiceRepository.findByRepairOrder_Id(1L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.calculateForOrder("RO-1001"))
                .isInstanceOf(OrderNotEligibleForPaymentException.class)
                .hasMessageContaining("no invoice");
    }

    @Test
    void calculateForOrder_isOnlyForFinanceAndAdmin() {
        invoice(orderWithHours(1L, "4.00", null), "180.00");
        access.actAs("reception1", UserRole.RECEPTIONIST);

        assertThatThrownBy(() -> service.calculateForOrder("RO-1001"))
                .isInstanceOf(UnauthorizedActionException.class);
    }

    // ---------- Split by hours ----------

    @Test
    void splitByHours_sharesAlwaysAddUpToTheOrderPay() {
        // 100.00 between three mechanics with 1 hour each: 33.33 x 3 = 99.99, the cent left goes to one of them
        Map<Mechanic, BigDecimal> hours = new LinkedHashMap<>();
        hours.put(TestData.mechanic(3L, Specialty.ENGINE), new BigDecimal("1.00"));
        hours.put(TestData.mechanic(1L, Specialty.ENGINE), new BigDecimal("1.00"));
        hours.put(TestData.mechanic(2L, Specialty.ENGINE), new BigDecimal("1.00"));

        List<MechanicShareResponse> shares = MechanicPayService.splitByHours(new BigDecimal("100.00"), hours);

        assertThat(shares).extracting(MechanicShareResponse::mechanicCode, MechanicShareResponse::pay)
                .containsExactly(
                        tuple("MEC-001", new BigDecimal("33.34")),
                        tuple("MEC-002", new BigDecimal("33.33")),
                        tuple("MEC-003", new BigDecimal("33.33")));
        assertThat(shares.stream().map(MechanicShareResponse::pay).reduce(BigDecimal.ZERO, BigDecimal::add))
                .isEqualByComparingTo("100.00");
    }

    // ---------- The rule ----------

    @Test
    void getCurrentRule_isTheDefaultUntilFinanceChangesIt() {
        PaymentRuleSetting rule = service.getCurrentRule();

        assertThat(rule.getId()).isNull();
        assertThat(rule.getType()).isEqualTo(PaymentRuleType.PERCENTAGE);
        assertThat(rule.getValue()).isEqualTo(new BigDecimal("60.00"));
    }

    @Test
    void changeRule_savesTheRuleAndAuditsOldAndNewValue() {
        PaymentRuleSetting saved = service.changeRule(PaymentRuleType.PERCENTAGE, new BigDecimal("55"));

        assertThat(saved.getValue()).isEqualTo(new BigDecimal("55.00"));
        assertThat(saved.getChangedBy()).isEqualTo("finance1");
        verify(ruleRepository).save(saved);
        verify(auditService).recordFieldChange("PaymentRule", "MECHANIC-PAY", "rule",
                "60.00% of the eligible amount", "55.00% of the eligible amount", "finance1");
    }

    @Test
    void changeRule_rejectsRateAboveHundredPercentAndChangesNothing() {
        assertThatThrownBy(() -> service.changeRule(PaymentRuleType.PERCENTAGE, new BigDecimal("120")))
                .isInstanceOf(InvalidPaymentRuleException.class);

        verify(ruleRepository, never()).save(any());
        verifyNoInteractions(auditService);
    }

    @Test
    void changeRule_isForbiddenForAMechanic() {
        access.actAsMechanic("engine1", engineMechanic);

        assertThatThrownBy(() -> service.changeRule(PaymentRuleType.FIXED_FEE, new BigDecimal("50")))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(ruleRepository, never()).save(any());
    }

    // ---------- Pay worksheet for a period ----------

    @Test
    void statement_totalsEachMechanicOverAllEligibleOrders() {
        RepairOrder first = invoice(orderWithHours(1L, "3.00", "1.00"), "180.00");  // 81.00 + 27.00
        RepairOrder second = invoice(orderWithHours(2L, "2.00", null), "90.00");    // 54.00
        when(repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(
                any(), eq(LocalDateTime.of(2026, 12, 1, 0, 0)), any()))
                .thenReturn(List.of(first, second));

        MechanicPayStatementResponse statement =
                service.statement(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31), null);

        assertThat(statement.orders()).hasSize(2);
        assertThat(statement.totals()).extracting(t -> t.mechanicCode(), t -> t.orders(), t -> t.pay())
                .containsExactly(
                        tuple("MEC-001", 2, new BigDecimal("135.00")),
                        tuple("MEC-002", 1, new BigDecimal("27.00")));
        assertThat(statement.totalPay()).isEqualByComparingTo("162.00");
    }

    @Test
    void statement_mechanicOnlySeesTheirOwnPay() {
        RepairOrder order = invoice(orderWithHours(1L, "3.00", "1.00"), "180.00");
        when(repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(any(), any(), any()))
                .thenReturn(List.of(order));
        access.actAsMechanic("body1", bodyworkMechanic);

        MechanicPayStatementResponse statement = service.statement(null, null, null);

        assertThat(statement.orders()).singleElement()
                .satisfies(line -> assertThat(line.shares()).extracting(MechanicShareResponse::mechanicCode)
                        .containsExactly("MEC-002"));
        assertThat(statement.totalPay()).isEqualByComparingTo("27.00");
        assertThatThrownBy(() -> service.statement(null, null, "MEC-001"))
                .isInstanceOf(UnauthorizedActionException.class);
    }

    @Test
    void statement_rejectsFromDateAfterToDate() {
        assertThatThrownBy(() -> service.statement(LocalDate.of(2026, 12, 31), LocalDate.of(2026, 12, 1), null))
                .isInstanceOf(InvalidRequestException.class);
    }

    // ---------- D6: more eligibility, filter and rule cases ----------

    @Test
    void statement_withoutDatesCoversThisMonthSoFar() {
        when(repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(any(), any(), any()))
                .thenReturn(List.of());

        MechanicPayStatementResponse statement = service.statement(null, null, null);

        // TestData.NOW is 2026-12-01 09:00
        assertThat(statement.from()).isEqualTo(LocalDate.of(2026, 12, 1));
        assertThat(statement.to()).isEqualTo(LocalDate.of(2026, 12, 1));
        verify(repairOrderRepository).findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(
                eq(java.util.EnumSet.of(RepairOrderStatus.INVOICED, RepairOrderStatus.CLOSED)),
                eq(LocalDateTime.of(2026, 12, 1, 0, 0)),
                eq(LocalDate.of(2026, 12, 1).atTime(java.time.LocalTime.MAX)));
        assertThat(statement.orders()).isEmpty();
        assertThat(statement.totalPay()).isEqualByComparingTo("0.00");
    }

    @Test
    void statement_financeCanFilterOneMechanic_anyCase() {
        RepairOrder shared = invoice(orderWithHours(1L, "3.00", "1.00"), "180.00");
        RepairOrder engineOnly = invoice(orderWithHours(2L, "2.00", null), "90.00");
        when(repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(any(), any(), any()))
                .thenReturn(List.of(shared, engineOnly));

        MechanicPayStatementResponse statement = service.statement(null, null, " mec-002 ");

        // MEC-002 did not work on RO-1002: that order is left out
        assertThat(statement.orders()).extracting(MechanicPayResponse::orderCode).containsExactly("RO-1001");
        assertThat(statement.totals()).singleElement()
                .satisfies(total -> assertThat(total.pay()).isEqualByComparingTo("27.00"));
    }

    @Test
    void statement_mechanicMayAskForTheirOwnCode() {
        RepairOrder order = invoice(orderWithHours(1L, "3.00", "1.00"), "180.00");
        when(repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(any(), any(), any()))
                .thenReturn(List.of(order));
        access.actAsMechanic("engine1", engineMechanic);

        MechanicPayStatementResponse statement = service.statement(null, null, "MEC-001");

        assertThat(statement.totalPay()).isEqualByComparingTo("81.00");
    }

    @Test
    void statement_skipsAnInvoicedOrderWhoseInvoiceIsMissing() {
        RepairOrder good = invoice(orderWithHours(1L, "4.00", null), "180.00");
        RepairOrder broken = TestData.finishWork(orderWithHours(2L, "2.00", null));
        broken.changeStatus(RepairOrderStatus.INVOICED, NOW);
        when(invoiceRepository.findByRepairOrder_Id(2L)).thenReturn(Optional.empty());
        when(repairOrderRepository.findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(any(), any(), any()))
                .thenReturn(List.of(good, broken));

        MechanicPayStatementResponse statement = service.statement(null, null, null);

        assertThat(statement.orders()).extracting(MechanicPayResponse::orderCode).containsExactly("RO-1001");
        assertThat(statement.totalPay()).isEqualByComparingTo("108.00");
    }

    @Test
    void calculateForOrder_rejectsInvoicedOrderWithoutLoggedHours() {
        // Cannot happen through the entities (a job needs hours to be completed): a guard against bad data
        RepairOrder order = org.mockito.Mockito.mock(RepairOrder.class);
        when(order.getId()).thenReturn(9L);
        when(order.getCode()).thenReturn("RO-1009");
        when(order.getStatus()).thenReturn(RepairOrderStatus.INVOICED);
        when(order.getTotalHours()).thenReturn(new BigDecimal("0.00"));
        when(repairOrderService.getOrder("RO-1009")).thenReturn(order);
        when(invoiceRepository.findByRepairOrder_Id(9L)).thenReturn(Optional.of(org.mockito.Mockito.mock(
                com.carworkshop.model.Invoice.class)));

        assertThatThrownBy(() -> service.calculateForOrder("RO-1009"))
                .isInstanceOf(OrderNotEligibleForPaymentException.class)
                .hasMessageContaining("no hours");
    }

    @Test
    void splitByHours_refusesToSplitWithoutHours() {
        Map<Mechanic, BigDecimal> none = Map.of(engineMechanic, BigDecimal.ZERO);

        assertThatThrownBy(() -> MechanicPayService.splitByHours(new BigDecimal("10.00"), none))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void changeRule_updatesTheSavedRuleInPlace() {
        PaymentRuleSetting saved = TestData.paymentRule(PaymentRuleType.PERCENTAGE, "60");
        when(ruleRepository.findFirstByOrderByIdAsc()).thenReturn(Optional.of(saved));
        access.actAs("admin1", UserRole.ADMIN);

        PaymentRuleSetting result = service.changeRule(PaymentRuleType.FIXED_FEE, new BigDecimal("50"));

        assertThat(result).isSameAs(saved);
        assertThat(result.getId()).isEqualTo(1L);
        assertThat(result.getType()).isEqualTo(PaymentRuleType.FIXED_FEE);
        assertThat(result.getChangedBy()).isEqualTo("admin1");
        verify(auditService).recordFieldChange("PaymentRule", "MECHANIC-PAY", "rule",
                "60.00% of the eligible amount", "fixed fee of 50.00 per order", "admin1");
    }

    @Test
    void anInvalidDefaultRuleStopsTheApplicationAtStartUp() {
        assertThatThrownBy(() -> new MechanicPayService(repairOrderService, repairOrderRepository, invoiceRepository,
                ruleRepository, access.policy(), auditService, TestData.fixedClock(),
                PaymentRuleType.PERCENTAGE, new BigDecimal("160")))
                .isInstanceOf(InvalidPaymentRuleException.class);
    }
}

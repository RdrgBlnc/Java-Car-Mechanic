package com.carworkshop.service;

import com.carworkshop.dto.request.PaymentRequest;
import com.carworkshop.exception.OverpaymentException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.Invoice;
import com.carworkshop.model.Payment;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.PaymentStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.PaymentRepository;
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

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** C4 payments on INV-0001 (300.00 EUR, as in Appendix E). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PaymentServiceTest {

    @Mock PaymentRepository paymentRepository;
    @Mock InvoiceService invoiceService;
    @Mock RepairOrderService repairOrderService;
    @Mock AuditService auditService;

    private final TestAccess access = new TestAccess();
    private PaymentService service;
    private RepairOrder order;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        service = new PaymentService(paymentRepository, invoiceService, repairOrderService, access.policy(),
                auditService, TestData.fixedClock());
        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        invoice = TestData.invoice(1L, order, TestData.approvedQuote(1L, order, "200.00", "140.00"),
                "180.00", "120.00");
        when(invoiceService.getInvoice("INV-0001")).thenReturn(invoice);
        when(paymentRepository.save(any())).thenAnswer(TestData.saveWithId(1L));
    }

    private Payment pay(String amount) {
        return service.recordPayment("INV-0001", new PaymentRequest(new BigDecimal(amount), PaymentMethod.CARD, "TPV-1"));
    }

    @Test
    void fullPaymentClosesTheRepairOrder() {
        access.actAs("finance1", UserRole.FINANCE);

        Payment payment = pay("300.00");

        assertThat(payment.getCode()).isEqualTo("PAY-0001");
        assertThat(invoice.getStatus()).isEqualTo(PaymentStatus.PAID);
        verify(auditService).recordStatusChange("Invoice", "INV-0001", PaymentStatus.PENDING, PaymentStatus.PAID,
                "finance1");
        verify(repairOrderService).transition(order, RepairOrderStatus.CLOSED, "finance1");
    }

    @Test
    void partialPaymentKeepsTheOrderOpenForTheRest() {
        access.actAs("reception1", UserRole.RECEPTIONIST);

        pay("250.00");

        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("50.00");
        verify(repairOrderService, never()).transition(any(), any(), any());
    }

    @Test
    void overpaymentIsRejectedAndNothingIsSaved() {
        access.actAs("finance1", UserRole.FINANCE);

        assertThatThrownBy(() -> pay("300.01")).isInstanceOf(OverpaymentException.class);
        verify(paymentRepository, never()).save(any());
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("0");
    }

    @Test
    void mechanicCannotRecordPayments() {
        access.actAs("engine1", UserRole.MECHANIC);

        assertThatThrownBy(() -> pay("10.00")).isInstanceOf(UnauthorizedActionException.class);
        verify(paymentRepository, never()).save(any());
    }
}

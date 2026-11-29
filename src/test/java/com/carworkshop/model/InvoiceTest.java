package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.OverpaymentException;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.PaymentStatus;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * C4 payment rules inside Invoice. The numbers follow Appendix E of the brief:
 * 300.00 charged, 250.00 paid, 50.00 outstanding.
 */
class InvoiceTest {

    private RepairOrder order;
    private Quote quote;
    private Invoice invoice;

    @BeforeEach
    void setUp() {
        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        quote = TestData.approvedQuote(1L, order, "200.00", "140.00");
        invoice = TestData.invoice(1L, order, quote, "180.00", "120.00"); // 300.00 actual
    }

    private Payment pay(String amount) {
        return invoice.registerPayment(new BigDecimal(amount), PaymentMethod.CARD, null, NOW, "finance1");
    }

    @Test
    void partialPaymentLeavesAnOutstandingBalance() {
        pay("250.00");

        assertThat(invoice.getTotalAmount()).isEqualByComparingTo("300.00");
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("250.00");
        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("50.00");
        assertThat(invoice.getStatus()).isEqualTo(PaymentStatus.PARTIALLY_PAID);
    }

    @Test
    void exactPaymentWrittenWithoutDecimalsMarksTheInvoicePaid() {
        // "300" and "300.00" are the same amount
        pay("300");

        assertThat(invoice.getOutstandingAmount()).isEqualByComparingTo("0");
        assertThat(invoice.isPaid()).isTrue();
    }

    @Test
    void paymentAboveTheOutstandingBalanceIsRejected() {
        pay("250.00");

        assertThatThrownBy(() -> pay("50.01"))
                .isInstanceOf(OverpaymentException.class)
                .hasMessageContaining("50.00 EUR still owed");
        assertThat(invoice.getPaidAmount()).isEqualByComparingTo("250.00");
    }

    @Test
    void fullyPaidInvoiceAcceptsNoMorePayments() {
        pay("300.00");

        assertThatThrownBy(() -> pay("1.00"))
                .isInstanceOf(OverpaymentException.class)
                .hasMessageContaining("already fully paid");
    }

    @Test
    void zeroOrNegativePaymentsAreRejected() {
        assertThatThrownBy(() -> pay("0.00")).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> pay("-10.00")).isInstanceOf(InvalidRequestException.class);
        assertThat(invoice.getStatus()).isEqualTo(PaymentStatus.PENDING);
    }

    @Test
    void invoiceKeepsEstimateAndActualAsSeparateNumbers() {
        assertThat(invoice.getQuotedAmount()).isEqualByComparingTo("340.00");
        assertThat(invoice.getDifferenceFromQuote()).isEqualByComparingTo("-40.00");
    }
}

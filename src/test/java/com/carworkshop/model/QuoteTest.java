package com.carworkshop.model;

import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Quote life cycle: DRAFT -> SENT -> APPROVED / REJECTED. */
class QuoteTest {

    private Quote quote;

    @BeforeEach
    void setUp() {
        RepairOrder order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        quote = TestData.quote(1L, order, "90.00", "25.00");
    }

    @Test
    void totalIsLabourPlusParts() {
        assertThat(quote.getTotalAmount()).isEqualByComparingTo("115.00");
        assertThat(quote.getStatus()).isEqualTo(QuoteStatus.DRAFT);
    }

    @Test
    void quoteMustBeSentBeforeTheCustomerCanApproveIt() {
        assertThatThrownBy(() -> quote.approve(NOW, "reception1"))
                .isInstanceOf(InvalidStatusTransitionException.class);

        quote.send(NOW);
        quote.approve(NOW, "reception1");

        assertThat(quote.isApproved()).isTrue();
        assertThat(quote.getDecidedBy()).isEqualTo("reception1");
    }

    @Test
    void sentQuoteCanNoLongerBeRecalculated() {
        quote.send(NOW);

        assertThatThrownBy(() -> quote.recalculate(new BigDecimal("100.00"), BigDecimal.ZERO))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(quote.getTotalAmount()).isEqualByComparingTo("115.00");
    }
}

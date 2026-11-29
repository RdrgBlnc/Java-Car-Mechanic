package com.carworkshop.model;

import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.PartUsageStatus;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Part lines on a job: status changes move the stock with them. */
class PartUsageTest {

    private SparePart pads;
    private EngineJob job;

    @BeforeEach
    void setUp() {
        pads = TestData.sparePart(); // 12.50 EUR, 10 in stock
        RepairOrder order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        job = TestData.addJob(order, TestData.engineJob(), 10L);
    }

    @Test
    void lineTotalUsesThePriceFromWhenThePartWasAdded() {
        PartUsage usage = TestData.partUsage(1L, job, pads, 2);

        pads.changeUnitPrice(new BigDecimal("20.00")); // catalogue price changes later

        assertThat(usage.getLineTotal()).isEqualByComparingTo("25.00");
    }

    @Test
    void plannedPartTouchesNoStockUntilItIsReservedAndUsed() {
        PartUsage usage = TestData.partUsage(1L, job, pads, 3);
        assertThat(pads.getAvailableQuantity()).isEqualTo(10);

        usage.reserve(NOW);
        assertThat(pads.getAvailableQuantity()).isEqualTo(7);

        usage.consume(NOW);
        assertThat(usage.getStatus()).isEqualTo(PartUsageStatus.CONSUMED);
        assertThat(pads.getStockQuantity()).isEqualTo(7);
        assertThat(pads.getReservedQuantity()).isZero();
    }

    @Test
    void usedPartCannotBeReleased() {
        PartUsage usage = TestData.partUsage(1L, job, pads, 1);
        usage.consume(NOW);

        assertThatThrownBy(() -> usage.release(NOW))
                .isInstanceOf(InvalidStatusTransitionException.class);
        assertThat(pads.getStockQuantity()).isEqualTo(9);
    }
}

package com.carworkshop.model;

import com.carworkshop.exception.InsufficientStockException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** F5 stock rules inside SparePart (no Spring, no database). */
class SparePartTest {

    private SparePart pads;

    @BeforeEach
    void setUp() {
        // 10 in stock, reorder level 2
        pads = TestData.sparePart();
    }

    @Test
    void reservingHoldsUnitsWithoutTakingThemOffTheShelf() {
        pads.reserve(3);

        assertThat(pads.getStockQuantity()).isEqualTo(10);
        assertThat(pads.getReservedQuantity()).isEqualTo(3);
        assertThat(pads.getAvailableQuantity()).isEqualTo(7);
    }

    @Test
    void reservingMoreThanIsAvailableThrowsInsufficientStock() {
        pads.reserve(8);

        assertThatThrownBy(() -> pads.reserve(3))
                .isInstanceOf(InsufficientStockException.class)
                .hasMessageContaining("requested 3, available 2");
        assertThat(pads.getReservedQuantity()).isEqualTo(8);
    }

    @Test
    void usingReservedUnitsLowersBothStockAndReservation() {
        pads.reserve(4);

        pads.consumeReserved(4);

        assertThat(pads.getStockQuantity()).isEqualTo(6);
        assertThat(pads.getReservedQuantity()).isZero();
        assertThat(pads.getAvailableQuantity()).isEqualTo(6);
    }

    @Test
    void unplannedUseCannotTakeUnitsReservedForAnotherOrder() {
        pads.reserve(9);

        assertThatThrownBy(() -> pads.consumeAvailable(2))
                .isInstanceOf(InsufficientStockException.class);
        assertThat(pads.getStockQuantity()).isEqualTo(10);
    }

    @Test
    void releasingAReservationMakesTheUnitsAvailableAgain() {
        pads.reserve(5);

        pads.releaseReservation(5);

        assertThat(pads.getAvailableQuantity()).isEqualTo(10);
    }

    @Test
    void lowStockWhenAvailableIsAtOrBelowTheReorderLevel() {
        assertThat(pads.isLowStock()).isFalse();

        pads.reserve(8); // 2 available, reorder level 2

        assertThat(pads.isLowStock()).isTrue();
    }

    @Test
    void stockCanOnlyBeAddedInPositiveQuantities() {
        assertThatThrownBy(() -> pads.addStock(0)).isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> pads.addStock(-5)).isInstanceOf(InvalidRequestException.class);

        pads.addStock(5);

        assertThat(pads.getStockQuantity()).isEqualTo(15);
    }
}

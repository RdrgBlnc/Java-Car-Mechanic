package com.carworkshop.service;

import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;

/** F6 money rules: estimate (quote) vs actual. Pure calculations, no mocks needed. */
class CostCalculatorTest {

    private final CostCalculator calculator = new CostCalculator(new BigDecimal("45.00"));

    private RepairOrder order;
    private EngineJob engine;       // 2.00 estimated hours
    private BodyworkJob bodywork;   // 3.00 estimated hours
    private Mechanic engineMechanic; // 45.00 / hour
    private SparePart pads;          // 12.50

    @BeforeEach
    void setUp() {
        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        engine = TestData.addJob(order, TestData.engineJob(), 10L);
        bodywork = TestData.addJob(order, TestData.bodyworkJob(), 11L);
        engineMechanic = TestData.mechanic(1L, Specialty.ENGINE);
        pads = TestData.sparePart();
    }

    @Test
    void estimatedLabourUsesTheHighestRateOfTheAssignedMechanicsOrTheDefaultRate() {
        Mechanic expensive = TestData.mechanic(3L, Specialty.ENGINE);
        expensive.changeHourlyRate(new BigDecimal("60.00"));
        engine.assignMechanic(engineMechanic);
        engine.assignMechanic(expensive);

        // engine: 2h x 60.00 = 120.00; bodywork (nobody assigned): 3h x 45.00 default = 135.00
        assertThat(calculator.estimatedLabour(order)).isEqualByComparingTo("255.00");
    }

    @Test
    void estimatedPartsCountPlannedAndReservedButNotReleasedOrUsedLines() {
        PartUsage planned = TestData.partUsage(1L, engine, pads, 2);   // 25.00
        PartUsage reserved = TestData.partUsage(2L, engine, pads, 1);  // 12.50
        reserved.reserve(NOW);
        PartUsage released = TestData.partUsage(3L, engine, pads, 4);
        released.release(NOW);

        assertThat(calculator.estimatedParts(List.of(planned, reserved, released))).isEqualByComparingTo("37.50");
    }

    @Test
    void actualCostIsHoursTimesMechanicRatePlusPartsUsed() {
        engine.assignMechanic(engineMechanic);
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, "2.5");          // 2.5 x 45.00 = 112.50
        PartUsage used = TestData.partUsage(1L, engine, pads, 2);   // 25.00
        used.consume(NOW);
        PartUsage notUsed = TestData.partUsage(2L, engine, pads, 1);

        List<PartUsage> usages = List.of(used, notUsed);

        assertThat(calculator.actualLabour(order)).isEqualByComparingTo("112.50");
        assertThat(calculator.actualParts(usages)).isEqualByComparingTo("25.00");
        assertThat(calculator.actualTotal(order, usages)).isEqualByComparingTo("137.50");
    }

    @Test
    void emptyOrderCostsZeroWithTwoDecimals() {
        RepairOrder empty = TestData.repairOrder(2L, TestData.vehicle(TestData.customer()));

        assertThat(calculator.estimatedLabour(empty)).isEqualTo(new BigDecimal("0.00"));
        assertThat(calculator.actualParts(List.of())).isEqualTo(new BigDecimal("0.00"));
    }
}

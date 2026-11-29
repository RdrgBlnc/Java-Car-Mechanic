package com.carworkshop.service;

import com.carworkshop.dto.response.CostSummaryResponse;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.QuoteStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.repository.InvoiceRepository;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.repository.QuoteRepository;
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
import static org.mockito.Mockito.when;

/** F6 cost summary. RO-1001 so far: 2.5 h x 45.00 = 112.50 labour + 25.00 parts = 137.50 actual. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class CostServiceTest {

    @Mock RepairOrderService repairOrderService;
    @Mock PartUsageRepository partUsageRepository;
    @Mock QuoteRepository quoteRepository;
    @Mock InvoiceRepository invoiceRepository;

    private CostService service;
    private RepairOrder order;

    @BeforeEach
    void setUp() {
        service = new CostService(repairOrderService, partUsageRepository, quoteRepository, invoiceRepository,
                new CostCalculator(new BigDecimal("45.00")));
        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        Mechanic mechanic = TestData.mechanic(1L, Specialty.ENGINE);
        engine.assignMechanic(mechanic);
        TestData.startWork(order);
        TestData.logHours(engine, mechanic, "2.5");
        PartUsage used = TestData.partUsage(1L, engine, TestData.sparePart(), 2);
        used.consume(NOW);

        when(partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(1L)).thenReturn(List.of(used));
        when(invoiceRepository.findByRepairOrder_Id(1L)).thenReturn(Optional.empty());
    }

    private void givenApprovedQuote(String labour, String parts) {
        when(quoteRepository.findFirstByRepairOrder_IdAndStatus(1L, QuoteStatus.APPROVED))
                .thenReturn(Optional.of(TestData.approvedQuote(1L, order, labour, parts)));
    }

    @Test
    void summaryComparesTheActualCostWithTheQuoteAndWarnsWhenItIsAbove() {
        givenApprovedQuote("90.00", "30.00"); // 120.00 quoted

        CostSummaryResponse summary = service.summarize(order);

        assertThat(summary.quotedTotal()).isEqualByComparingTo("120.00");
        assertThat(summary.actualTotal()).isEqualByComparingTo("137.50");
        assertThat(summary.differenceFromQuote()).isEqualByComparingTo("17.50");
        assertThat(summary.remainingQuote()).isEqualByComparingTo("-17.50");
        assertThat(summary.overQuote()).isTrue();
        assertThat(summary.warning()).contains("by 17.50 EUR");
    }

    @Test
    void withoutAnApprovedQuoteThereIsNoBudgetToCompareWith() {
        when(quoteRepository.findFirstByRepairOrder_IdAndStatus(1L, QuoteStatus.APPROVED)).thenReturn(Optional.empty());

        CostSummaryResponse summary = service.summarize(order);

        assertThat(summary.quotedTotal()).isNull();
        assertThat(summary.overQuote()).isFalse();
        assertThat(summary.warning()).contains("No approved quote");
        assertThat(summary.actualTotal()).isEqualByComparingTo("137.50");
    }

    @Test
    void noWarningWhileTheActualCostIsWithinTheQuote() {
        givenApprovedQuote("150.00", "50.00"); // 200.00 quoted

        assertThat(service.overQuoteWarning(order)).isEmpty();
        assertThat(service.summarize(order).remainingQuote()).isEqualByComparingTo("62.50");
    }
}

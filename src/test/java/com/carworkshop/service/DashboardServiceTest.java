package com.carworkshop.service;

import com.carworkshop.model.Invoice;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.repository.CustomerRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.when;

/** C6 dashboard: read-only figures (Appendix H). */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class DashboardServiceTest {

    @Mock RepairOrderService repairOrderService;
    @Mock AppointmentService appointmentService;
    @Mock SparePartService sparePartService;
    @Mock InvoiceService invoiceService;
    @Mock CustomerRepository customerRepository;
    @Mock AccessPolicy accessPolicy;

    @Test
    void dashboardAddsUpWhatIsStillOwedAndListsLowStockAndActiveOrders() {
        DashboardService service = new DashboardService(repairOrderService, appointmentService, sparePartService,
                invoiceService, customerRepository, accessPolicy, TestData.fixedClock());
        RepairOrder first = TestData.repairOrder(1L, TestData.vehicle(TestData.customer()));
        RepairOrder second = TestData.repairOrder(2L, TestData.vehicle(2L, TestData.customer(), "5678DEF"));
        Invoice partlyPaid = TestData.invoice(1L, first, TestData.approvedQuote(1L, first, "200.00", "140.00"),
                "180.00", "120.00");
        partlyPaid.registerPayment(new BigDecimal("250.00"), PaymentMethod.CASH, null, NOW, "finance1"); // 50 owed
        Invoice unpaid = TestData.invoice(2L, second, TestData.approvedQuote(2L, second, "100.00", "0.00"),
                "100.00", "0.00"); // 100 owed

        when(customerRepository.count()).thenReturn(125L);
        when(repairOrderService.findOrders(isNull(), isNull(), isNull(), isNull())).thenReturn(List.of(first));
        when(appointmentService.getAppointmentsForDay(eq(NOW.toLocalDate()), isNull())).thenReturn(List.of());
        when(sparePartService.listParts(isNull(), eq(true))).thenReturn(List.of(TestData.sparePart(1L, "BP-1",
                "Brake pads", "12.50", 1, 2)));
        when(invoiceService.listInvoices(true)).thenReturn(List.of(partlyPaid, unpaid));

        DashboardService.DashboardView view = service.build();

        assertThat(view.registeredCustomers()).isEqualTo(125L);
        assertThat(view.outstandingTotal()).isEqualByComparingTo("150.00");
        assertThat(view.activeOrders()).extracting(DashboardService.OrderRow::code).containsExactly("RO-1001");
        assertThat(view.lowStockParts()).extracting(DashboardService.PartRow::available).containsExactly(1);
        assertThat(view.todaysAppointments()).isEmpty();
        assertThat(view.date()).isEqualTo(NOW.toLocalDate());
    }
}

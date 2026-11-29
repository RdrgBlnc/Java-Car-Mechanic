package com.carworkshop.controller;

import com.carworkshop.service.DashboardService;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.util.List;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.view;

/** Integration test (bonus, C6): the Thymeleaf dashboard renders the figures it is given. */
@WebMvcTest(DashboardController.class)
class DashboardControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    DashboardService dashboardService;

    @Test
    void dashboardPageShowsOrdersLowStockAndOutstandingPayments() throws Exception {
        DashboardService.DashboardView view = new DashboardService.DashboardView(
                TestData.NOW.toLocalDate(), 125,
                List.of(new DashboardService.OrderRow("RO-1001", "1234ABC", "John Smith", "IN_PROGRESS",
                        "01/12/2026 09:00")),
                List.of(new DashboardService.AppointmentRow("10:30", "Mary Jones", "5678DEF", "Michael Brown",
                        "REPAIR", "CONFIRMED")),
                List.of(new DashboardService.PartRow("PRT-0001", "Brake pads", 1, 2)),
                List.of(new DashboardService.InvoiceRow("INV-0001", "RO-1000", "Peter White",
                        new BigDecimal("300.00"), new BigDecimal("50.00"), "PARTIALLY_PAID")),
                new BigDecimal("50.00"));
        when(dashboardService.build()).thenReturn(view);

        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(view().name("dashboard"))
                .andExpect(content().string(containsString("RO-1001")))
                .andExpect(content().string(containsString("Mary Jones")))
                .andExpect(content().string(containsString("PRT-0001")))
                .andExpect(content().string(containsString("50.00 EUR")))
                .andExpect(content().string(containsString("01/12/2026")));
    }
}

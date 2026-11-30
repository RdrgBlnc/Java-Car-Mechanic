package com.carworkshop.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * D5: the whole application starts with the demo data, and the demo scenario works through the API.
 * Uses its own in-memory database, so other test contexts cannot drop its tables.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:demodata;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class DemoDataIntegrationTest {

    @Autowired MockMvc mockMvc;

    @Test
    void johnSmithHasTwoCars() throws Exception {
        mockMvc.perform(get("/api/customers/CUS-0001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.lastName").value("Smith"))
                .andExpect(jsonPath("$.vehicles.length()").value(2));
    }

    @Test
    void invoicedOrderPaysMechanicsSplitByHours() throws Exception {
        // 60% of 175.00 labour = 105.00; 3 h engine : 1 h bodywork
        mockMvc.perform(get("/api/repair-orders/RO-1002/mechanic-pay").header(ApiHeaders.CURRENT_USER, "finance1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orderPay").value(105.0))
                .andExpect(jsonPath("$.shares[0].mechanicCode").value("MEC-001"))
                .andExpect(jsonPath("$.shares[0].pay").value(78.75))
                .andExpect(jsonPath("$.shares[1].pay").value(26.25));
    }

    @Test
    void orderInProgressIsNotEligibleForMechanicPay() throws Exception {
        mockMvc.perform(get("/api/repair-orders/RO-1001/mechanic-pay").header(ApiHeaders.CURRENT_USER, "finance1"))
                .andExpect(status().isUnprocessableEntity());
    }

    @Test
    void dashboardShowsTheDemoData() throws Exception {
        mockMvc.perform(get("/dashboard"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("John Smith")))
                .andExpect(content().string(containsString("Timing belt kit")));
    }
}

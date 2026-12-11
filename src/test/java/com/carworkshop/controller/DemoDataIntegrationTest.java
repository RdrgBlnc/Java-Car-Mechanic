package com.carworkshop.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import com.carworkshop.security.HeaderUserContext;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
        mockMvc.perform(get("/api/customers/CUS-0001").header(ApiHeaders.CURRENT_USER, "reception1"))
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
        mockMvc.perform(get("/dashboard").sessionAttr(HeaderUserContext.SESSION_USER, "reception1"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("John Smith")))
                .andExpect(content().string(containsString("Timing belt kit")));
    }

    @Test
    void mechanicSeesOnlyTheirOwnLinesInThePayWorksheet() throws Exception {
        mockMvc.perform(get("/api/mechanic-pay").header(ApiHeaders.CURRENT_USER, "body1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.orders[0].orderCode").value("RO-1002"))
                .andExpect(jsonPath("$.orders[0].shares.length()").value(1))
                .andExpect(jsonPath("$.totals[0].mechanicCode").value("MEC-002"))
                .andExpect(jsonPath("$.totalPay").value(26.25));
        mockMvc.perform(get("/api/mechanic-pay?mechanic=MEC-001").header(ApiHeaders.CURRENT_USER, "body1"))
                .andExpect(status().isForbidden());
    }

    @Test
    @DirtiesContext // changes the stored rule
    void financeSwitchesToAFixedFee_andThePayFollows() throws Exception {
        mockMvc.perform(get("/api/mechanic-pay/rule").header(ApiHeaders.CURRENT_USER, "finance1"))
                .andExpect(jsonPath("$.type").value("PERCENTAGE"))
                .andExpect(jsonPath("$.defaultRule").value(true));

        mockMvc.perform(put("/api/mechanic-pay/rule").header(ApiHeaders.CURRENT_USER, "finance1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"FIXED_FEE\", \"value\": 50}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("fixed fee of 50.00 per order"))
                .andExpect(jsonPath("$.defaultRule").value(false))
                .andExpect(jsonPath("$.changedBy").value("finance1"));

        // 50.00 split 3 h : 1 h
        mockMvc.perform(get("/api/repair-orders/RO-1002/mechanic-pay").header(ApiHeaders.CURRENT_USER, "finance1"))
                .andExpect(jsonPath("$.orderPay").value(50.0))
                .andExpect(jsonPath("$.shares[0].pay").value(37.5))
                .andExpect(jsonPath("$.shares[1].pay").value(12.5));
        mockMvc.perform(get("/api/audit?entityType=PaymentRule").header(ApiHeaders.CURRENT_USER, "admin1"))
                .andExpect(jsonPath("$.entries[0].newValue").value("fixed fee of 50.00 per order"));
    }

    @Test
    void invalidRuleRequestsAreRejectedWithTheFieldOrTheReason() throws Exception {
        mockMvc.perform(put("/api/mechanic-pay/rule").header(ApiHeaders.CURRENT_USER, "finance1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"value\": 50}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.type").exists());
        mockMvc.perform(put("/api/mechanic-pay/rule").header(ApiHeaders.CURRENT_USER, "finance1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"BONUS\", \"value\": 50}"))
                .andExpect(status().isBadRequest());
        mockMvc.perform(put("/api/mechanic-pay/rule").header(ApiHeaders.CURRENT_USER, "finance1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"type\": \"FIXED_FEE\", \"value\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("greater than 0")));
    }
}

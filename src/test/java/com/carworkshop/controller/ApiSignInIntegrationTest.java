package com.carworkshop.controller;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * No REST read works without a user: every {@code GET /api/...} answers 403 with the usual JSON error body,
 * and the same request with a valid {@code X-User-Id} works. Runs against the start-up demo data.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:api-sign-in-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
class ApiSignInIntegrationTest {

    @Autowired MockMvc mockMvc;

    @ParameterizedTest
    @ValueSource(strings = {
            "/api/customers", "/api/customers/CUS-0001", "/api/customers/CUS-0001/vehicles",
            "/api/vehicles/VEH-0001", "/api/vehicles?plate=1234ABC",
            "/api/mechanics", "/api/mechanics/MEC-001",
            "/api/appointments", "/api/appointments?customer=CUS-0001",
            "/api/repair-orders", "/api/repair-orders/RO-1001", "/api/repair-orders/RO-1001/work-logs",
            "/api/repair-orders/RO-1001/parts", "/api/repair-orders/RO-1001/costs",
            "/api/repair-orders/RO-1001/quotes", "/api/repair-orders/RO-1001/lock",
            "/api/repair-orders/RO-1002/invoice", "/api/invoices", "/api/invoices/INV-0001",
            "/api/invoices/INV-0001/payments",
            "/api/parts", "/api/parts/PRT-0001", "/api/quotes/QUO-0001",
            "/api/notifications", "/api/mechanic-pay/rule"})
    void readWithoutAUser_isForbiddenWithTheStandardErrorBody(String url) throws Exception {
        mockMvc.perform(get(url))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("Forbidden"))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("requires a user")))
                .andExpect(jsonPath("$.path").value(url.split("\\?")[0]));

        mockMvc.perform(get(url).header(ApiHeaders.CURRENT_USER, "admin1"))
                .andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"nobody", "  "})
    void readWithAnUnknownOrBlankUser_isForbidden(String user) throws Exception {
        mockMvc.perform(get("/api/customers").header(ApiHeaders.CURRENT_USER, user))
                .andExpect(status().isForbidden());
    }
}

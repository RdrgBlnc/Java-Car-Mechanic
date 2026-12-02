package com.carworkshop.controller;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test (bonus): every web page renders with the start-up demo data (config/DataLoader)
 * and has the navigation bar. Uses its own in-memory database so the demo rows never reach the other tests.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:web-pages-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@DirtiesContext
class WebPagesTest {

    @Autowired
    MockMvc mockMvc;

    private void pageShows(String url, String... texts) throws Exception {
        var result = mockMvc.perform(get(url))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Repair orders"))); // navigation bar
        for (String text : texts) {
            result.andExpect(content().string(containsString(text)));
        }
    }

    @Test
    void everyPageRendersWithTheStartUpDemoData() throws Exception {
        pageShows("/dashboard", "Dashboard", "RO-1001");
        pageShows("/customers", "John Smith", "Mary Jones");
        pageShows("/customers?search=jones", "Mary Jones");
        pageShows("/customers/CUS-0001", "5678DEF", "RO-1002");
        pageShows("/appointments", "Appointments");
        pageShows("/mechanics", "Michael Brown", "engine1");
        pageShows("/repair-orders", "RO-1001", "1234ABC");
        pageShows("/repair-orders?status=INVOICED", "RO-1002");
        pageShows("/repair-orders/RO-1001", "Repair dent on rear bumper", "Sara Lopez", "QUO-0001", "Not invoiced yet");
        pageShows("/repair-orders/RO-1002", "QUO-0002", "INV-0001", "PAY-0001", "82.50 EUR");
        pageShows("/parts", "Brake pads (front)", "LOW");
        pageShows("/parts?lowStock=true", "Timing belt kit");
        pageShows("/invoices", "INV-0001");
        pageShows("/invoices?outstanding=true", "82.50 EUR");
    }
}

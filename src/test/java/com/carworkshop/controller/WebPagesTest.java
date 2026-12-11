package com.carworkshop.controller;

import com.carworkshop.security.HeaderUserContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

import static org.hamcrest.Matchers.containsString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test (bonus): every web page renders with the start-up demo data (config/DataLoader),
 * with the logo and the navigation bar. Uses its own in-memory database so the demo rows never reach
 * the other tests.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:web-pages-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@DirtiesContext
class WebPagesTest {

    @Autowired
    MockMvc mockMvc;

    private ResultActions pageShows(String url, String user, String... texts) throws Exception {
        var request = get(url);
        if (user == null && !url.equals("/login")) {
            user = "reception1";
        }
        if (user != null) {
            request.sessionAttr(HeaderUserContext.SESSION_USER, user);
        }
        var result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("/images/logo.svg")))   // logo
                .andExpect(content().string(containsString("Repair orders")));     // navigation bar
        for (String text : texts) {
            result.andExpect(content().string(containsString(text)));
        }
        return result;
    }

    @Test
    void everyPageRendersWithTheStartUpDemoData() throws Exception {
        pageShows("/dashboard", null, "Dashboard", "RO-1001", "Sign out");
        pageShows("/customers", null, "John Smith", "Mary Jones", "New customer");
        pageShows("/customers?search=jones", null, "Mary Jones");
        pageShows("/customers/CUS-0001", null, "5678DEF", "RO-1002", "Add a vehicle");
        pageShows("/appointments", null, "Appointments", "Book an appointment");
        pageShows("/mechanics", null, "Michael Brown", "engine1", "Register a mechanic");
        pageShows("/repair-orders", null, "RO-1001", "1234ABC", "Open a repair order");
        pageShows("/repair-orders?status=INVOICED", null, "RO-1002");
        pageShows("/repair-orders/RO-1001", null, "Repair dent on rear bumper", "Sara Lopez", "QUO-0001",
                "Not invoiced yet", "Nobody is editing this order");
        pageShows("/repair-orders/RO-1002", null, "QUO-0002", "INV-0001", "PAY-0001", "82.50 EUR", "Record a payment");
        pageShows("/parts", null, "Brake pads (front)", "LOW", "New spare part");
        pageShows("/parts?lowStock=true", null, "Timing belt kit");
        pageShows("/invoices", null, "INV-0001");
        pageShows("/invoices?outstanding=true", null, "82.50 EUR");
        pageShows("/login", null, "Rita Reception", "finance1", "engine1");
    }

    @Test
    void financePagesNeedAFinanceOrAdminUser() throws Exception {
        pageShows("/mechanic-pay", "finance1", "Mechanic pay", "RO-1002", "78.75 EUR", "26.25 EUR",
                "Change the payment rule", "Frank Finance");
        pageShows("/audit", "admin1", "Audit log", "RepairOrder RO-1001");
        pageShows("/audit?order=RO-1002", "finance1", "INV-0001");

        // Not signed in: sent to the sign-in page. Signed in with the wrong role: a 403 error page (not JSON)
        mockMvc.perform(get("/audit"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
        mockMvc.perform(get("/mechanic-pay").sessionAttr(HeaderUserContext.SESSION_USER, "reception1"))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("not allowed")));
    }

    @Test
    void pagesWithoutSignIn_redirectToTheSignInPageWithAMessage() throws Exception {
        for (String page : new String[] {"/", "/dashboard", "/customers", "/customers/CUS-0001", "/appointments",
                "/repair-orders", "/repair-orders/RO-1001", "/parts", "/invoices", "/mechanics"}) {
            mockMvc.perform(get(page))
                    .andExpect(status().is3xxRedirection())
                    .andExpect(redirectedUrl("/login"))
                    .andExpect(flash().attribute("error", "Please sign in to continue"));
        }
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk());
    }

    @Test
    void unknownCodeShowsANotFoundPage() throws Exception {
        mockMvc.perform(get("/repair-orders/RO-9999")
                        .sessionAttr(HeaderUserContext.SESSION_USER, "reception1"))
                .andExpect(status().isNotFound())
                .andExpect(content().string(containsString("RO-9999")))
                .andExpect(content().string(containsString("Back to the dashboard")));
    }

    @Test
    void signInKeepsTheUserInTheSession_andSignOutForgetsIt() throws Exception {
        mockMvc.perform(post("/login").param("username", "Reception1"))
                .andExpect(redirectedUrl("/dashboard"))
                .andExpect(flash().attribute("message", containsString("Rita Reception")))
                .andExpect(request().sessionAttribute(HeaderUserContext.SESSION_USER, "reception1"));

        mockMvc.perform(post("/login").param("username", "nobody"))
                .andExpect(redirectedUrl("/login"))
                .andExpect(flash().attributeExists("error"));

        mockMvc.perform(post("/logout").sessionAttr(HeaderUserContext.SESSION_USER, "reception1"))
                .andExpect(redirectedUrl("/login"));

        pageShows("/dashboard", "reception1", "Rita Reception", "RECEPTIONIST", "Sign out");
    }
}

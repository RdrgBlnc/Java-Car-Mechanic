package com.carworkshop.controller;

import com.carworkshop.model.enums.AppointmentStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.repository.AppointmentRepository;
import com.carworkshop.repository.QuoteRepository;
import com.carworkshop.repository.RepairOrderRepository;
import com.carworkshop.repository.SparePartRepository;
import com.carworkshop.repository.VehicleRepository;
import com.carworkshop.security.HeaderUserContext;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.annotation.DirtiesContext;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.flash;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrlPattern;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test (bonus): the forms of the web pages, signed in as the demo users. Each form goes
 * through the same service as the REST API, so roles, locks and business rules apply.
 * Own in-memory database with the DataLoader demo data; not @Transactional, so every form commits
 * like in the real application.
 */
@SpringBootTest(properties = "spring.datasource.url=jdbc:h2:mem:web-forms-test;DB_CLOSE_DELAY=-1")
@AutoConfigureMockMvc
@DirtiesContext
class WebFormsFlowTest {

    @Autowired MockMvc mockMvc;
    @Autowired RepairOrderRepository orders;
    @Autowired AppointmentRepository appointments;
    @Autowired SparePartRepository parts;
    @Autowired VehicleRepository vehicles;
    @Autowired QuoteRepository quotes;
    @Autowired TransactionTemplate transaction;

    private static MockHttpServletRequestBuilder as(String user, MockHttpServletRequestBuilder request) {
        return request.sessionAttr(HeaderUserContext.SESSION_USER, user);
    }

    /** Posts a form, expects a green message and returns where the browser is sent. */
    private String submit(String user, MockHttpServletRequestBuilder form) throws Exception {
        return mockMvc.perform(as(user, form))
                .andExpect(status().is3xxRedirection())
                .andExpect(flash().attributeExists("message"))
                .andExpect(flash().attribute("error", (Object) null))
                .andReturn().getResponse().getRedirectedUrl();
    }

    private Long firstJobId(String orderCode) {
        return transaction.execute(tx -> orders.findByCode(orderCode).orElseThrow().getJobs().get(0).getId());
    }

    private RepairOrderStatus statusOf(String orderCode) {
        return orders.findByCode(orderCode).orElseThrow().getStatus();
    }

    @Test
    void wholeRepairThroughTheForms_customerToClosedOrder() throws Exception {
        // Receptionist: customer, vehicle, order, job, mechanic, quote
        String customerPage = submit("reception1", post("/customers")
                .param("firstName", "Laura").param("lastName", "Web").param("phone", "+34 622 000 111")
                .param("email", "laura.web@example.com"));
        assertThat(customerPage).startsWith("/customers/CUS-");
        String customerCode = customerPage.substring("/customers/".length());

        submit("reception1", post(customerPage + "/vehicles")
                .param("licensePlate", "7777WEB").param("brand", "Opel").param("model", "Corsa")
                .param("manufactureYear", "2019").param("mileageKm", "60000"));

        String orderPage = submit("reception1", post("/repair-orders")
                .param("vehicleCode", vehicleCodeOf("7777WEB"))
                .param("problemDescription", "Engine warning light"));
        assertThat(orderPage).startsWith("/repair-orders/RO-");
        String order = orderPage.substring("/repair-orders/".length());

        submit("reception1", post(orderPage + "/jobs").param("type", "ENGINE")
                .param("description", "Diagnose and fix the warning light").param("estimatedHours", "2")
                .param("detail", "Sensors"));
        Long job = firstJobId(order);
        submit("reception1", post(orderPage + "/jobs/" + job + "/mechanics").param("mechanicCode", "MEC-001"));

        submit("reception1", post(orderPage + "/quotes").param("notes", "Valid for 15 days"));
        String quote = latestQuoteOf(order);
        submit("reception1", post(orderPage + "/quotes/" + quote + "/send"));
        submit("reception1", post(orderPage + "/quotes/" + quote + "/approve"));
        assertThat(statusOf(order)).isEqualTo(RepairOrderStatus.APPROVED);
        submit("reception1", post(orderPage + "/status").param("status", "IN_PROGRESS"));
        submit("reception1", post(orderPage + "/unlock")); // "Finish editing": the mechanic can take over

        // Mechanic: hours, job done, order completed
        submit("engine1", post(orderPage + "/jobs/" + job + "/hours").param("hours", "1.5")
                .param("workDate", LocalDate.now().toString()).param("notes", "Sensor replaced"));
        submit("engine1", post(orderPage + "/jobs/" + job + "/complete"));
        submit("engine1", post(orderPage + "/status").param("status", "COMPLETED"));
        submit("engine1", post(orderPage + "/unlock"));

        // Finance: invoice 1.5 h x 45.00 = 67.50, paid in full -> CLOSED
        submit("finance1", post(orderPage + "/invoice"));
        assertThat(statusOf(order)).isEqualTo(RepairOrderStatus.INVOICED);
        submit("finance1", post(orderPage + "/payments").param("amount", "67.50").param("method", "CARD"));
        assertThat(statusOf(order)).isEqualTo(RepairOrderStatus.CLOSED);

        mockMvc.perform(as("finance1", get(orderPage)))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("CLOSED")))
                .andExpect(content().string(containsString("67.50 EUR")));
        mockMvc.perform(as("finance1", get("/customers/" + customerCode)))
                .andExpect(content().string(containsString("7777WEB")))
                .andExpect(content().string(containsString(order)));
    }

    @Test
    void bookAppointment_thenConfirmIt() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(3).truncatedTo(ChronoUnit.DAYS).plusHours(15);
        String page = submit("reception1", post("/appointments")
                .param("vehicleCode", vehicleCodeOf("9012GHJ")) // Mary Jones' Renault
                .param("mechanicCode", "MEC-003").param("startTime", start.toString())
                .param("durationMinutes", "45").param("type", "DIAGNOSIS").param("notes", "Battery check"));
        assertThat(page).isEqualTo("/appointments?date=" + start.toLocalDate());

        String booked = transaction.execute(tx -> {
            var appointment = appointments.findAll().stream()
                    .filter(a -> "Battery check".equals(a.getNotes())).findFirst().orElseThrow();
            assertThat(appointment.getCustomer().getFullName()).isEqualTo("Mary Jones"); // owner of the vehicle
            assertThat(appointment.getStatus()).isEqualTo(AppointmentStatus.PENDING);
            return appointment.getCode();
        });

        submit("reception1", post("/appointments/" + booked + "/confirm").param("back", page));
        assertThat(appointments.findByCode(booked).orElseThrow().getStatus())
                .isEqualTo(AppointmentStatus.CONFIRMED);

        mockMvc.perform(as("reception1", get(page)))
                .andExpect(content().string(containsString(booked)))
                .andExpect(content().string(containsString("CONFIRMED")));
    }

    @Test
    void businessRuleError_isShownOnThePage_andNothingIsSaved() throws Exception {
        LocalDateTime start = LocalDateTime.now().plusDays(4).truncatedTo(ChronoUnit.DAYS).plusHours(10);
        submit("reception1", post("/appointments").param("vehicleCode", vehicleCodeOf("1234ABC"))
                .param("mechanicCode", "MEC-002").param("startTime", start.toString())
                .param("durationMinutes", "60").param("type", "REPAIR"));
        long before = appointments.count();

        // Same mechanic, overlapping slot -> AppointmentConflictException, shown as a red message
        mockMvc.perform(as("reception1", post("/appointments").param("vehicleCode", vehicleCodeOf("5678DEF"))
                        .param("mechanicCode", "MEC-002").param("startTime", start.plusMinutes(30).toString())
                        .param("durationMinutes", "60").param("type", "REPAIR")))
                .andExpect(redirectedUrl("/appointments"))
                .andExpect(flash().attribute("error", containsString("MEC-002")));
        assertThat(appointments.count()).isEqualTo(before);
    }

    @Test
    void wrongRoleOrWrongValue_isRefusedWithTheReason() throws Exception {
        // A mechanic cannot register customers
        mockMvc.perform(as("engine1", post("/customers").param("firstName", "No").param("lastName", "Way")
                        .param("phone", "+34 600 999 999")))
                .andExpect(redirectedUrl("/customers"))
                .andExpect(flash().attribute("error", containsString("not allowed")));

        // Nobody signed in
        mockMvc.perform(post("/parts").param("partNumber", "X-1").param("name", "Test")
                        .param("unitPrice", "1.00").param("initialStock", "1").param("reorderLevel", "0"))
                .andExpect(redirectedUrl("/parts"))
                .andExpect(flash().attribute("error", containsString("sign in")));

        // Bean Validation messages of the DTO, like the REST API
        mockMvc.perform(as("parts1", post("/parts").param("partNumber", "X-2").param("name", "Test")
                        .param("unitPrice", "abc").param("initialStock", "1").param("reorderLevel", "0")))
                .andExpect(flash().attribute("error", containsString("Unit price must be a number")));
        mockMvc.perform(as("parts1", post("/parts").param("partNumber", "").param("name", "Test")
                        .param("unitPrice", "2.50").param("initialStock", "1").param("reorderLevel", "0")))
                .andExpect(flash().attribute("error", containsString("Part number is required")));
    }

    @Test
    void partsManagerAddsAPart_andReceivesStock() throws Exception {
        submit("parts1", post("/parts").param("partNumber", "WB-450").param("name", "Wiper blade")
                .param("unitPrice", "11.90").param("initialStock", "2").param("reorderLevel", "4"));
        var wiper = parts.findAll().stream().filter(p -> "WB-450".equals(p.getPartNumber())).findFirst().orElseThrow();
        assertThat(wiper.isLowStock()).isTrue();

        mockMvc.perform(as("parts1", post("/parts/" + wiper.getCode() + "/stock").param("quantity", "10")
                        .param("back", "https://evil.example")))
                .andExpect(redirectedUrl("/parts")) // never redirects to another site
                .andExpect(flash().attributeExists("message"));
        assertThat(parts.findByCode(wiper.getCode()).orElseThrow().getStockQuantity()).isEqualTo(12);
    }

    @Test
    void financeChangesThePayRule_fromThePage() throws Exception {
        submit("finance1", post("/mechanic-pay/rule").param("type", "FIXED_FEE").param("value", "50"));
        mockMvc.perform(as("finance1", get("/mechanic-pay")))
                .andExpect(content().string(containsString("fixed fee of 50.00 per order")));
        submit("finance1", post("/mechanic-pay/rule").param("type", "PERCENTAGE").param("value", "60"));

        mockMvc.perform(as("reception1", post("/mechanic-pay/rule").param("type", "PERCENTAGE").param("value", "99")))
                .andExpect(redirectedUrlPattern("/mechanic-pay*"))
                .andExpect(flash().attribute("error", startsWith("User 'reception1'")));
    }

    private String vehicleCodeOf(String plate) {
        return vehicles.findAll().stream()
                .filter(v -> v.getLicensePlate().equalsIgnoreCase(plate))
                .findFirst().orElseThrow().getCode();
    }

    private String latestQuoteOf(String orderCode) {
        return transaction.execute(tx -> quotes.findByRepairOrder_IdOrderByIdDesc(
                orders.findByCode(orderCode).orElseThrow().getId()).get(0).getCode());
    }
}

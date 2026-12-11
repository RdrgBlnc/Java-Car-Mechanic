package com.carworkshop.controller;

import com.carworkshop.model.AppUser;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.CustomerRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.repository.VehicleRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test (bonus): Person C's whole flow through HTTP and the real H2 database.
 * part in stock -> planned on a job -> quote sent and approved (part reserved) -> work and part used
 * -> order completed -> invoice -> payments -> order CLOSED. Rolled back after the test.
 *
 * Expected money: 2 h x 45.00 = 90.00 labour + 2 x 12.50 = 25.00 parts = 115.00.
 */
@SpringBootTest(properties = {"workshop.seed-users=false", "workshop.demo-data=false",
        "spring.datasource.url=jdbc:h2:mem:flow-tests;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@Transactional
class BillingFlowIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired CustomerRepository customers;
    @Autowired VehicleRepository vehicles;
    @Autowired MechanicRepository mechanics;
    @Autowired AppUserRepository users;

    private String vehicleCode;
    private String mechanicCode;

    @BeforeEach
    void setUp() {
        users.save(new AppUser("reception1", "Rita Reception", UserRole.RECEPTIONIST));
        users.save(new AppUser("parts1", "Paula Parts", UserRole.PARTS_MANAGER));
        users.save(new AppUser("finance1", "Frank Finance", UserRole.FINANCE));
        AppUser engineUser = users.save(new AppUser("engine1", "Michael Brown", UserRole.MECHANIC));

        Customer customer = customers.save(new Customer("John", "Smith", "+34 600 000 000",
                "john.billing@example.com", "Madrid", LocalDate.now()));
        customer.assignCode(BusinessCode.CUSTOMER.format(customer.getId()));
        Vehicle vehicle = vehicles.save(new Vehicle(customer, "4321BIL", "Seat", "Leon", 2019, 80_000, null));
        vehicle.assignCode(BusinessCode.VEHICLE.format(vehicle.getId()));
        vehicleCode = vehicle.getCode();

        Mechanic mechanic = mechanics.save(new Mechanic("Michael", "Brown", Specialty.ENGINE, new BigDecimal("45.00")));
        mechanic.assignCode(BusinessCode.MECHANIC.format(mechanic.getId()));
        mechanic.linkUser(engineUser);
        mechanicCode = mechanic.getCode();
    }

    private ResultActions send(String user, MockHttpServletRequestBuilder request, String json) throws Exception {
        return mockMvc.perform(request.header(ApiHeaders.CURRENT_USER, user)
                .contentType(MediaType.APPLICATION_JSON).content(json == null ? "" : json));
    }

    private static String read(ResultActions result, String path) throws Exception {
        return JsonPath.read(result.andReturn().getResponse().getContentAsString(), path).toString();
    }

    @Test
    void fromPlannedPartToClosedOrder() throws Exception {
        // C1: the parts manager adds a part with 10 units in stock
        String partCode = read(send("parts1", post("/api/parts"),
                "{\"partNumber\": \"bp-100\", \"name\": \"Brake pads\", \"unitPrice\": 12.50,"
                        + " \"initialStock\": 10, \"reorderLevel\": 2}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.partNumber").value("BP-100")), "$.code");

        // B: order with an engine job and its mechanic
        String order = read(send("reception1", post("/api/repair-orders"),
                "{\"vehicleCode\": \"" + vehicleCode + "\", \"problemDescription\": \"Brakes squeal\"}")
                .andExpect(status().isCreated()), "$.code");
        String jobId = read(send("reception1", post("/api/repair-orders/" + order + "/jobs"),
                "{\"type\": \"ENGINE\", \"description\": \"Replace pads\", \"estimatedHours\": 2}")
                .andExpect(status().isCreated()), "$.id");
        String jobUrl = "/api/repair-orders/" + order + "/jobs/" + jobId;
        send("reception1", post(jobUrl + "/mechanics"), "{\"mechanicCode\": \"" + mechanicCode + "\"}")
                .andExpect(status().isOk());

        // C2: the part is planned on the job (no stock change yet)
        String usageId = read(send("reception1", post(jobUrl + "/parts"),
                "{\"partCode\": \"" + partCode + "\", \"quantity\": 2}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PLANNED")), "$.id");

        // C3: quote = 90.00 labour + 25.00 parts, sent and approved -> part reserved
        String quote = read(send("reception1", post("/api/repair-orders/" + order + "/quotes"), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(115.0))
                .andExpect(jsonPath("$.status").value("DRAFT")), "$.code");
        send("reception1", post("/api/quotes/" + quote + "/send"), null).andExpect(status().isOk());
        send("reception1", post("/api/quotes/" + quote + "/approve"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
        mockMvc.perform(get("/api/parts/" + partCode).header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.reservedQuantity").value(2))
                .andExpect(jsonPath("$.availableQuantity").value(8));

        // Work: in progress, 2 hours logged, the reserved part is used
        send("reception1", patch("/api/repair-orders/" + order + "/status"), "{\"status\": \"IN_PROGRESS\"}")
                .andExpect(status().isOk());
        send("engine1", post(jobUrl + "/work-logs"), "{\"hours\": 2}").andExpect(status().isCreated());
        send("engine1", post(jobUrl + "/parts/" + usageId + "/consume"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CONSUMED"));
        send("engine1", post(jobUrl + "/complete"), null).andExpect(status().isOk());
        send("reception1", patch("/api/repair-orders/" + order + "/status"), "{\"status\": \"COMPLETED\"}")
                .andExpect(status().isOk());

        // F6: actual = quote, no warning
        mockMvc.perform(get("/api/repair-orders/" + order + "/costs").header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.actualTotal").value(115.0))
                .andExpect(jsonPath("$.quotedTotal").value(115.0))
                .andExpect(jsonPath("$.overQuote").value(false));

        // F7: no mechanic pay while the order is only completed
        send("finance1", get("/api/repair-orders/" + order + "/mechanic-pay"), null)
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("not invoiced")));

        // C4: only finance invoices; the order becomes INVOICED
        send("reception1", post("/api/repair-orders/" + order + "/invoice"), null)
                .andExpect(status().isForbidden());
        String invoice = read(send("finance1", post("/api/repair-orders/" + order + "/invoice"), null)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.totalAmount").value(115.0))
                .andExpect(jsonPath("$.status").value("PENDING")), "$.code");

        // F7: invoiced -> 60% of the 90.00 labour (parts are not paid on); an invalid rule is refused
        send("finance1", get("/api/repair-orders/" + order + "/mechanic-pay"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.eligibleAmount").value(90.0))
                .andExpect(jsonPath("$.orderPay").value(54.0))
                .andExpect(jsonPath("$.shares[0].hours").value(2.0));
        send("finance1", put("/api/mechanic-pay/rule"), "{\"type\": \"PERCENTAGE\", \"value\": 150}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("above 100")));

        // Payments: 100 now, an overpayment is refused, the last 15 closes the order
        send("finance1", post("/api/invoices/" + invoice + "/payments"), "{\"amount\": 100, \"method\": \"CARD\"}")
                .andExpect(status().isCreated());
        send("finance1", post("/api/invoices/" + invoice + "/payments"), "{\"amount\": 20, \"method\": \"CASH\"}")
                .andExpect(status().isUnprocessableEntity())
                .andExpect(jsonPath("$.message").value(containsString("15.00 EUR still owed")));
        send("finance1", post("/api/invoices/" + invoice + "/payments"), "{\"amount\": 15.00, \"method\": \"CASH\"}")
                .andExpect(status().isCreated());

        mockMvc.perform(get("/api/invoices/" + invoice).header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.status").value("PAID"))
                .andExpect(jsonPath("$.outstandingAmount").value(0.0))
                .andExpect(jsonPath("$.payments.length()").value(2));
        mockMvc.perform(get("/api/repair-orders/" + order).header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.status").value("CLOSED"));
        mockMvc.perform(get("/api/parts/" + partCode).header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.stockQuantity").value(8))
                .andExpect(jsonPath("$.reservedQuantity").value(0));

        // F9: the order's whole history (order, job, quote, invoice, payments) for finance; not for a mechanic
        send("finance1", get("/api/repair-orders/" + order + "/audit"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.entries[0].entityType").value("RepairOrder"))
                .andExpect(jsonPath("$.entries[0].newValue").value("CLOSED"))
                .andExpect(jsonPath("$.entries[?(@.entityId == '" + quote + "')]").isNotEmpty())
                .andExpect(jsonPath("$.entries[?(@.entityId == '" + invoice + "')]").isNotEmpty())
                .andExpect(jsonPath("$.entries[?(@.entityType == 'Payment')]", hasSize(2)))
                .andExpect(jsonPath("$.entries[?(@.entityType == 'RepairJob')]").isNotEmpty());
        send("finance1", get("/api/audit?user=finance1&entityType=Payment"), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalMatches").value(2));
        send("engine1", get("/api/audit?order=" + order), null)
                .andExpect(status().isForbidden());
    }
}

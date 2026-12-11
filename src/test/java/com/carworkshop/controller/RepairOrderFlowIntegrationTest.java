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
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test (bonus): the whole F2 flow through HTTP and the real H2 database,
 * with the user given in the X-User-Id header. Rolled back after the test.
 */
@SpringBootTest(properties = {"workshop.seed-users=false", "workshop.demo-data=false",
        "spring.datasource.url=jdbc:h2:mem:flow-tests;DB_CLOSE_DELAY=-1"})
@AutoConfigureMockMvc
@Transactional
class RepairOrderFlowIntegrationTest {

    @Autowired MockMvc mockMvc;
    @Autowired CustomerRepository customers;
    @Autowired VehicleRepository vehicles;
    @Autowired MechanicRepository mechanics;
    @Autowired AppUserRepository users;

    private String vehicleCode;
    private String engineMechanicCode;

    @BeforeEach
    void setUp() {
        users.save(new AppUser("reception1", "Rita Reception", UserRole.RECEPTIONIST));
        Customer customer = customers.save(new Customer("John", "Smith", "+34 600 000 000",
                "john.flow@example.com", "Madrid", LocalDate.now()));
        customer.assignCode(BusinessCode.CUSTOMER.format(customer.getId()));
        Vehicle vehicle = vehicles.save(new Vehicle(customer, "9999XYZ", "Seat", "Ibiza", 2018, 60_000, null));
        vehicle.assignCode(BusinessCode.VEHICLE.format(vehicle.getId()));
        vehicleCode = vehicle.getCode();
        engineMechanicCode = mechanic("engine1", Specialty.ENGINE).getCode();
        mechanic("body1", Specialty.BODYWORK);
    }

    private Mechanic mechanic(String username, Specialty specialty) {
        AppUser user = users.save(new AppUser(username, "User " + username, UserRole.MECHANIC));
        Mechanic mechanic = mechanics.save(new Mechanic("Mec", username, specialty, new BigDecimal("40")));
        mechanic.assignCode(BusinessCode.MECHANIC.format(mechanic.getId()));
        mechanic.linkUser(user);
        return mechanic;
    }

    private ResultActions send(String user, MockHttpServletRequestBuilder request,
                               String json) throws Exception {
        return mockMvc.perform(request.header(ApiHeaders.CURRENT_USER, user)
                .contentType(MediaType.APPLICATION_JSON).content(json == null ? "" : json));
    }

    @Test
    void openOrderAddJobAssignLogHoursAndComplete() throws Exception {
        String orderJson = send("reception1", post("/api/repair-orders"),
                "{\"vehicleCode\": \"" + vehicleCode + "\", \"problemDescription\": \"Brakes squeal\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andExpect(jsonPath("$.openedBy").value("reception1"))
                .andReturn().getResponse().getContentAsString();
        String code = JsonPath.read(orderJson, "$.code");

        String jobJson = send("reception1", post("/api/repair-orders/" + code + "/jobs"),
                "{\"type\": \"ENGINE\", \"description\": \"Replace pads\", \"estimatedHours\": 2, \"component\": \"Brakes\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("ENGINE"))
                .andExpect(jsonPath("$.component").value("Brakes"))
                .andExpect(jsonPath("$.bodyArea").doesNotExist())
                .andReturn().getResponse().getContentAsString();
        Integer jobId = JsonPath.read(jobJson, "$.id");
        String jobUrl = "/api/repair-orders/" + code + "/jobs/" + jobId;

        send("reception1", post(jobUrl + "/mechanics"), "{\"mechanicCode\": \"" + engineMechanicCode + "\"}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.mechanics[0].code").value(engineMechanicCode));

        for (String next : new String[]{"QUOTED", "APPROVED", "IN_PROGRESS"}) {
            send("reception1", patch("/api/repair-orders/" + code + "/status"), "{\"status\": \"" + next + "\"}")
                    .andExpect(status().isOk());
        }

        // B4: the bodywork technician may not touch the engine job
        send("body1", post(jobUrl + "/work-logs"), "{\"hours\": 1}")
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403));

        send("engine1", post(jobUrl + "/work-logs"), "{\"hours\": 2.5, \"notes\": \"Pads and discs\"}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.mechanicCode").value(engineMechanicCode))
                .andExpect(jsonPath("$.hours").value(2.5));

        send("engine1", post(jobUrl + "/complete"), null).andExpect(status().isOk());

        // F8: reception1 edited the order last, so it still holds the order lock -> read-only for engine1
        String completeOrder = "{\"status\": \"COMPLETED\"}";
        send("engine1", patch("/api/repair-orders/" + code + "/status"), completeOrder)
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.message").value(containsString("reception1")));
        send("engine1", get("/api/repair-orders/" + code + "/lock"), null)
                .andExpect(jsonPath("$.lockedBy").value("reception1"))
                .andExpect(jsonPath("$.readOnly").value(true));

        send("reception1", delete("/api/repair-orders/" + code + "/lock"), null)
                .andExpect(status().isNoContent());
        send("engine1", patch("/api/repair-orders/" + code + "/status"), completeOrder)
                .andExpect(status().isOk());
        send("engine1", get("/api/repair-orders/" + code + "/lock"), null)
                .andExpect(jsonPath("$.heldByYou").value(true));

        mockMvc.perform(get("/api/repair-orders/" + code).header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("COMPLETED"))
                .andExpect(jsonPath("$.totalHours").value(2.5))
                .andExpect(jsonPath("$.jobs[0].completed").value(true));
        mockMvc.perform(get("/api/repair-orders/" + code + "/work-logs").header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.length()").value(1));

        // F4: completing the order sent exactly one "car ready" notice
        mockMvc.perform(get("/api/notifications").param("reference", code).header(ApiHeaders.CURRENT_USER, "reception1"))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type").value("CAR_READY"))
                .andExpect(jsonPath("$[0].contact").value("john.flow@example.com"));
    }

    @Test
    void requestWithoutUserIsForbidden() throws Exception {
        mockMvc.perform(post("/api/repair-orders").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"vehicleCode\": \"" + vehicleCode + "\", \"problemDescription\": \"Noise\"}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").value(containsString("X-User-Id")));
    }
}

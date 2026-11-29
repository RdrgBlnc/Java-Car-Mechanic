package com.carworkshop.controller;

import com.carworkshop.exception.CustomerNotFoundException;
import com.carworkshop.security.HeaderUserContext;
import com.carworkshop.testdata.TestData;
import com.carworkshop.service.CustomerService;
import com.carworkshop.service.VehicleService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Integration test (bonus, does not count towards the 25 unit tests):
 * proves that validation errors and business exceptions reach the user
 * as a clean JSON error body through the GlobalExceptionHandler.
 */
@WebMvcTest(CustomerController.class)
@Import(HeaderUserContext.class)
class CustomerControllerTest {

    @Autowired
    MockMvc mockMvc;

    @MockitoBean
    CustomerService customerService;

    @MockitoBean
    VehicleService vehicleService;

    @Test
    void registerCustomer_withInvalidBody_returns400AndNamesTheWrongFields() throws Exception {
        String body = """
                {"firstName": "", "lastName": "Smith", "phone": "+34 600 000 000", "email": "wrong"}
                """;

        mockMvc.perform(post("/api/customers").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.path").value("/api/customers"))
                .andExpect(jsonPath("$.fieldErrors.firstName").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());

        verifyNoInteractions(customerService);
    }

    @Test
    void getCustomer_withUnknownCode_returns404WithMessage() throws Exception {
        when(customerService.getCustomer("CUS-9999")).thenThrow(new CustomerNotFoundException("CUS-9999"));

        mockMvc.perform(get("/api/customers/CUS-9999"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Not Found"))
                .andExpect(jsonPath("$.message").value("Customer not found: CUS-9999"));
    }

    @Test
    void registerCustomer_passesTheUserFromTheHeaderToTheService() throws Exception {
        when(customerService.registerCustomer(any(), eq("reception1"))).thenReturn(TestData.customer());
        String body = """
                {"firstName": "John", "lastName": "Smith", "phone": "+34 600 000 000", "email": "john@example.com"}
                """;

        mockMvc.perform(post("/api/customers").header(ApiHeaders.CURRENT_USER, "Reception1")
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.code").value("CUS-0001"));

        verify(customerService).registerCustomer(any(), eq("reception1"));
    }
}

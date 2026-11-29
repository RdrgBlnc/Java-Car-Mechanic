package com.carworkshop.exception;

import com.carworkshop.dto.response.ErrorResponse;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

/** Plain unit test: calls the handler methods directly, no Spring context needed. */
class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler = new GlobalExceptionHandler();
    private final MockHttpServletRequest request = new MockHttpServletRequest("GET", "/api/customers/CUS-9999");

    @Test
    void handleNotFound_returns404WithConsistentErrorBody() {
        ResponseEntity<ErrorResponse> response =
                handler.handleNotFound(new CustomerNotFoundException("CUS-9999"), request);

        assertEquals(HttpStatus.NOT_FOUND, response.getStatusCode());
        ErrorResponse body = response.getBody();
        assertNotNull(body);
        assertNotNull(body.timestamp());
        assertEquals(404, body.status());
        assertEquals("Not Found", body.error());
        assertEquals("Customer not found: CUS-9999", body.message());
        assertEquals("/api/customers/CUS-9999", body.path());
        assertNull(body.fieldErrors());
    }

    @Test
    void handleConflict_returns409ForAppointmentClash() {
        ResponseEntity<ErrorResponse> response = handler.handleConflict(
                new DuplicateResourceException("Vehicle", "licence plate", "1234ABC"), request);

        assertEquals(HttpStatus.CONFLICT, response.getStatusCode());
    }

    @Test
    void handleBusinessRule_returns422ForBrokenRule() {
        ResponseEntity<ErrorResponse> response = handler.handleBusinessRule(
                new QuoteExceededException("RO-1001", new BigDecimal("200.00"), new BigDecimal("250.00")), request);

        assertEquals(HttpStatus.UNPROCESSABLE_ENTITY, response.getStatusCode());
        assertEquals(422, response.getBody().status());
    }

    @Test
    void handleInvalidRequest_returns400ForInvalidPaymentRule() {
        ResponseEntity<ErrorResponse> response = handler.handleInvalidRequest(
                new InvalidPaymentRuleException("Rate must be between 0 and 100"), request);

        assertEquals(HttpStatus.BAD_REQUEST, response.getStatusCode());
    }

    @Test
    void handleUnexpected_returns500WithoutLeakingInternalDetails() {
        ResponseEntity<ErrorResponse> response = handler.handleUnexpected(
                new IllegalStateException("database password is secret123"), request);

        assertEquals(HttpStatus.INTERNAL_SERVER_ERROR, response.getStatusCode());
        assertFalse(response.getBody().message().contains("secret123"));
    }
}

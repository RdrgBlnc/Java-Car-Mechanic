package com.carworkshop.dto;

import com.carworkshop.dto.request.AppointmentRequest;
import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.dto.request.VehicleRequest;
import com.carworkshop.model.enums.AppointmentType;
import com.carworkshop.testdata.TestData;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/** Checks the Bean Validation annotations on the request DTOs (what @Valid enforces). */
class RequestValidationTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void closeFactory() {
        factory.close();
    }

    private static <T> Set<String> invalidFields(T request) {
        return validator.validate(request).stream()
                .map(ConstraintViolation::getPropertyPath)
                .map(Object::toString)
                .collect(Collectors.toSet());
    }

    @Test
    void customerRequest_withValidData_hasNoViolations() {
        assertThat(invalidFields(TestData.customerRequest())).isEmpty();
    }

    @Test
    void customerRequest_reportsBlankNameInvalidEmailAndBadPhone() {
        CustomerRequest request = new CustomerRequest(" ", "Smith", "call me", "not-an-email", null, null);

        assertThat(invalidFields(request)).containsExactlyInAnyOrder("firstName", "phone", "email");
    }

    @Test
    void vehicleRequest_rejectsNegativeMileageAndShortVin() {
        VehicleRequest request = new VehicleRequest("1234ABC", "Seat", "Leon", 2019, -5, "ABC123");

        assertThat(invalidFields(request)).containsExactlyInAnyOrder("mileageKm", "vin");
    }

    @Test
    void appointmentRequest_rejectsDurationOutsideAllowedRange() {
        AppointmentRequest request = new AppointmentRequest("CUS-0001", "VEH-0001", "MEC-001",
                LocalDateTime.now().plusDays(1), 5, AppointmentType.REPAIR, null);

        assertThat(invalidFields(request)).containsExactly("durationMinutes");
    }
}

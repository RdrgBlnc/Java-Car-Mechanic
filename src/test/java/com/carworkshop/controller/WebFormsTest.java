package com.carworkshop.controller;

import com.carworkshop.dto.request.PaymentRequest;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.enums.PaymentMethod;
import jakarta.validation.Validation;
import jakarta.validation.ValidatorFactory;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** Unit tests of the helpers that turn HTML form fields into request values. */
class WebFormsTest {

    private static ValidatorFactory factory;
    private static WebForms forms;

    @BeforeAll
    static void createValidator() {
        factory = Validation.buildDefaultValidatorFactory();
        forms = new WebForms(factory.getValidator());
    }

    @AfterAll
    static void closeValidator() {
        factory.close();
    }

    @Test
    void emptyFieldsBecomeNull_andTextIsTrimmed() {
        assertThat(WebForms.text("  John ")).isEqualTo("John");
        assertThat(WebForms.text("   ")).isNull();
        assertThat(WebForms.decimal("", "Amount")).isNull();
        assertThat(WebForms.integer(null, "Year")).isNull();
    }

    @Test
    void numbersDatesAndEnumsAreParsed() {
        assertThat(WebForms.decimal("12,50", "Amount")).isEqualByComparingTo(new BigDecimal("12.50"));
        assertThat(WebForms.integer(" 2019 ", "Year")).isEqualTo(2019);
        assertThat(WebForms.date("2026-12-04", "Date")).isEqualTo(LocalDate.of(2026, 12, 4));
        assertThat(WebForms.dateTime("2026-12-04T10:30", "Start")).isEqualTo(LocalDateTime.of(2026, 12, 4, 10, 30));
        assertThat(WebForms.enumValue(PaymentMethod.class, "card", "Method")).isEqualTo(PaymentMethod.CARD);
        assertThat(WebForms.checked("true")).isTrue();
        assertThat(WebForms.checked(null)).isFalse();
    }

    @Test
    void wrongValues_throwInvalidRequestWithTheFieldName() {
        assertThatThrownBy(() -> WebForms.decimal("abc", "Unit price"))
                .isInstanceOf(InvalidRequestException.class).hasMessageContaining("Unit price must be a number");
        assertThrows(InvalidRequestException.class, () -> WebForms.integer("1.5", "Quantity"));
        assertThrows(InvalidRequestException.class, () -> WebForms.date("04/12/2026", "Date"));
        assertThrows(InvalidRequestException.class, () -> WebForms.enumValue(PaymentMethod.class, "BITCOIN", "Method"));
    }

    @Test
    void validate_usesTheBeanValidationMessagesOfTheDto() {
        assertThatThrownBy(() -> forms.validate(new PaymentRequest(new BigDecimal("-1"), null, null)))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("Amount must be greater than zero")
                .hasMessageContaining("Payment method is required");

        PaymentRequest valid = new PaymentRequest(new BigDecimal("10.00"), PaymentMethod.CASH, null);
        assertThat(forms.validate(valid)).isSameAs(valid);
    }

    @Test
    void returnPath_staysInsideTheApplication() {
        assertThat(WebForms.safeReturnPath("/appointments?date=2026-12-04", "/x")).isEqualTo("/appointments?date=2026-12-04");
        assertThat(WebForms.safeReturnPath("https://evil.example", "/x")).isEqualTo("/x");
        assertThat(WebForms.safeReturnPath("//evil.example", "/x")).isEqualTo("/x");
        assertThat(WebForms.safeReturnPath("/\\evil.example", "/x")).isEqualTo("/x");
        assertThat(WebForms.safeReturnPath(null, "/x")).isEqualTo("/x");
    }
}

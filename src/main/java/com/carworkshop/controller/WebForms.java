package com.carworkshop.controller;

import com.carworkshop.exception.InvalidRequestException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Turns the text fields of an HTML form into the values the request DTOs expect.
 * A wrong value throws {@link InvalidRequestException} with a message for the user, so the web pages
 * show the same messages as the REST API (the DTOs keep their Bean Validation rules).
 */
@Component
public class WebForms {

    private final Validator validator;

    public WebForms(Validator validator) {
        this.validator = validator;
    }

    /** Runs the Bean Validation rules of a request DTO, like {@code @Valid} does for the REST API. */
    public <T> T validate(T request) {
        Set<ConstraintViolation<T>> violations = validator.validate(request);
        if (!violations.isEmpty()) {
            throw new InvalidRequestException(violations.stream()
                    .map(ConstraintViolation::getMessage)
                    .sorted()
                    .collect(Collectors.joining("; ")));
        }
        return request;
    }

    /** Trimmed text, or null when the field was left empty. */
    public static String text(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }

    public static BigDecimal decimal(String value, String label) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        try {
            return new BigDecimal(text.replace(',', '.'));
        } catch (NumberFormatException e) {
            throw new InvalidRequestException(label + " must be a number (was '" + text + "')");
        }
    }

    public static Integer integer(String value, String label) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        try {
            return Integer.valueOf(text);
        } catch (NumberFormatException e) {
            throw new InvalidRequestException(label + " must be a whole number (was '" + text + "')");
        }
    }

    /** From an {@code <input type="date">}: 2026-12-04. */
    public static LocalDate date(String value, String label) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        try {
            return LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException(label + " must be a date like 2026-12-04 (was '" + text + "')");
        }
    }

    /** From an {@code <input type="datetime-local">}: 2026-12-04T10:30. */
    public static LocalDateTime dateTime(String value, String label) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        try {
            return LocalDateTime.parse(text);
        } catch (DateTimeParseException e) {
            throw new InvalidRequestException(label + " must be a date and time like 2026-12-04T10:30 (was '"
                    + text + "')");
        }
    }

    public static <E extends Enum<E>> E enumValue(Class<E> type, String value, String label) {
        String text = text(value);
        if (text == null) {
            return null;
        }
        try {
            return Enum.valueOf(type, text.toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new InvalidRequestException(label + " '" + text + "' is not valid");
        }
    }

    /** A checkbox is sent only when it is ticked. */
    public static boolean checked(String value) {
        return value != null && !value.isBlank() && !"false".equalsIgnoreCase(value.trim());
    }

    /**
     * Where to go back after a form: only a path inside this application, never another site
     * (a value like {@code //evil.example} or {@code https://...} falls back to {@code fallback}).
     */
    public static String safeReturnPath(String back, String fallback) {
        String path = text(back);
        if (path == null || !path.startsWith("/") || path.startsWith("//") || path.contains("\\")
                || path.contains("\r") || path.contains("\n")) {
            return fallback;
        }
        return path;
    }
}

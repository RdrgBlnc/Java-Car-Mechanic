package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Small checks that every entity uses in its constructor and setters,
 * so an entity can never be in an invalid state.
 * They throw InvalidRequestException (400), never a raw IllegalArgumentException.
 */
public final class DomainValidation {

    private DomainValidation() {
    }

    public static String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new InvalidRequestException(fieldName + " is required");
        }
        return value.trim();
    }

    /** Returns the trimmed text, or null when it is empty. */
    public static String optionalText(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }

    public static <T> T requireNonNull(T value, String fieldName) {
        if (value == null) {
            throw new InvalidRequestException(fieldName + " is required");
        }
        return value;
    }

    public static int requireBetween(int value, int min, int max, String fieldName) {
        if (value < min || value > max) {
            throw new InvalidRequestException(fieldName + " must be between " + min + " and " + max + " (was " + value + ")");
        }
        return value;
    }

    /** Money must be greater than zero. Returns it rounded to 2 decimals. */
    public static BigDecimal requirePositiveAmount(BigDecimal value, String fieldName) {
        requireNonNull(value, fieldName);
        if (value.signum() <= 0) {
            throw new InvalidRequestException(fieldName + " must be greater than zero");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    /** Money must be zero or more. Returns it rounded to 2 decimals. */
    public static BigDecimal requireNonNegativeAmount(BigDecimal value, String fieldName) {
        requireNonNull(value, fieldName);
        if (value.signum() < 0) {
            throw new InvalidRequestException(fieldName + " cannot be negative");
        }
        return value.setScale(2, RoundingMode.HALF_UP);
    }
}

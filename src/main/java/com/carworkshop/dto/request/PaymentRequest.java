package com.carworkshop.dto.request;

import com.carworkshop.model.enums.PaymentMethod;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record PaymentRequest(
        @NotNull(message = "Amount is required")
        @DecimalMin(value = "0.01", message = "Amount must be greater than zero")
        @Digits(integer = 10, fraction = 2, message = "Amount can have at most 2 decimals")
        BigDecimal amount,

        @NotNull(message = "Payment method is required (CASH, CARD or BANK_TRANSFER)")
        PaymentMethod method,

        @Size(max = 60, message = "Reference can have at most 60 characters")
        String reference
) {
}

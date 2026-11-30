package com.carworkshop.dto.request;

import com.carworkshop.model.enums.PaymentRuleType;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;

import java.math.BigDecimal;

/** {"type": "PERCENTAGE", "value": 60} or {"type": "FIXED_FEE", "value": 50.00}. The range is checked by the rule. */
public record PaymentRuleRequest(
        @NotNull(message = "Rule type is required (PERCENTAGE or FIXED_FEE)")
        PaymentRuleType type,
        @NotNull(message = "Value is required")
        @Digits(integer = 8, fraction = 2, message = "Value can have at most 2 decimals")
        BigDecimal value
) {
}

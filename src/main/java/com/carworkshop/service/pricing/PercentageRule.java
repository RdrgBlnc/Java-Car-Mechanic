package com.carworkshop.service.pricing;

import com.carworkshop.exception.InvalidPaymentRuleException;
import com.carworkshop.model.DomainValidation;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pays a percentage of the eligible amount, e.g. 60% of 180.00 = 108.00 (Appendix F).
 * The percentage must be greater than 0 and at most 100; it is kept with 2 decimals, so
 * {@code new PercentageRule(60)} and {@code new PercentageRule(new BigDecimal("60.00"))} are equal.
 */
public record PercentageRule(BigDecimal percentage) implements PaymentRule {

    private static final BigDecimal HUNDRED = new BigDecimal("100");

    public PercentageRule {
        if (percentage == null) {
            throw new InvalidPaymentRuleException("Percentage is required");
        }
        // Rounded first, so 0.001 is rejected instead of becoming 0.00
        percentage = percentage.setScale(2, RoundingMode.HALF_UP);
        if (percentage.signum() <= 0) {
            throw new InvalidPaymentRuleException("Percentage must be greater than 0 (was " + percentage.toPlainString() + ")");
        }
        if (percentage.compareTo(HUNDRED) > 0) {
            throw new InvalidPaymentRuleException("Percentage cannot be above 100 (was " + percentage.toPlainString() + ")");
        }
    }

    public PercentageRule(int percentage) {
        this(BigDecimal.valueOf(percentage));
    }

    @Override
    public BigDecimal calculate(BigDecimal eligibleAmount) {
        BigDecimal amount = DomainValidation.requireNonNegativeAmount(eligibleAmount, "Eligible amount");
        return amount.multiply(percentage).divide(HUNDRED, 2, RoundingMode.HALF_UP);
    }

    @Override
    public String describe() {
        return percentage.toPlainString() + "% of the eligible amount";
    }
}

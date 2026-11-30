package com.carworkshop.service.pricing;

import com.carworkshop.exception.InvalidPaymentRuleException;
import com.carworkshop.model.DomainValidation;

import java.math.BigDecimal;
import java.math.RoundingMode;

/**
 * Pays the same fee for every eligible order, whatever it cost, e.g. 50.00 per order.
 * On a shared order the fee is split between the mechanics by hours (D3).
 * The fee must be greater than 0; it is kept with 2 decimals.
 */
public record FixedFeeRule(BigDecimal fee) implements PaymentRule {

    public FixedFeeRule {
        if (fee == null) {
            throw new InvalidPaymentRuleException("Fee is required");
        }
        // Rounded first, so 0.001 is rejected instead of becoming 0.00
        fee = fee.setScale(2, RoundingMode.HALF_UP);
        if (fee.signum() <= 0) {
            throw new InvalidPaymentRuleException("Fee must be greater than 0 (was " + fee.toPlainString() + ")");
        }
    }

    @Override
    public BigDecimal calculate(BigDecimal eligibleAmount) {
        // The amount does not change the fee, but a negative amount still means a bug upstream.
        DomainValidation.requireNonNegativeAmount(eligibleAmount, "Eligible amount");
        return fee;
    }

    @Override
    public String describe() {
        return "fixed fee of " + fee.toPlainString() + " per order";
    }
}

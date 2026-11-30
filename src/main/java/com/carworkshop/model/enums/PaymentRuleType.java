package com.carworkshop.model.enums;

import com.carworkshop.service.pricing.FixedFeeRule;
import com.carworkshop.service.pricing.PaymentRule;
import com.carworkshop.service.pricing.PercentageRule;

import java.math.BigDecimal;

/** The kinds of mechanic payment rule finance can choose from (F7). */
public enum PaymentRuleType {
    /** Value = percentage of the order's actual labour, e.g. 60.00. */
    PERCENTAGE,
    /** Value = the same fee for every eligible order, e.g. 50.00. */
    FIXED_FEE;

    /** Builds the rule; an invalid value throws InvalidPaymentRuleException (400). */
    public PaymentRule toRule(BigDecimal value) {
        return switch (this) {
            case PERCENTAGE -> new PercentageRule(value);
            case FIXED_FEE -> new FixedFeeRule(value);
        };
    }
}

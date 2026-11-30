package com.carworkshop.service.pricing;

import java.math.BigDecimal;

/**
 * How much a mechanic is paid for an order (F7, Strategy pattern).
 *
 * <p>A rule only does the arithmetic: it gets the eligible amount of an order (the actual labour of a
 * completed and invoiced order) and returns the pay for the whole order. Checking that the order is
 * eligible, and splitting the pay between mechanics by hours, is the job of the mechanic-pay service (D3).
 * A new kind of rule is one new class; nothing else changes.
 *
 * <p>Implementations are plain Java, immutable, validated when created
 * ({@link com.carworkshop.exception.InvalidPaymentRuleException}, 400) and use BigDecimal with
 * 2 decimals, rounded HALF_UP.
 */
public interface PaymentRule {

    /**
     * @param eligibleAmount the amount the rule is applied to; zero or more
     * @return the pay for the whole order, with 2 decimals
     */
    BigDecimal calculate(BigDecimal eligibleAmount);

    /** Short text for the audit log and the API, e.g. "60.00% of the eligible amount". */
    String describe();
}

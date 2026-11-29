package com.carworkshop.exception;

import java.math.BigDecimal;

/** The actual cost goes over the quote the customer approved (step C3). */
public class QuoteExceededException extends BusinessRuleException {

    private final BigDecimal approvedAmount;
    private final BigDecimal actualAmount;

    public QuoteExceededException(String orderCode, BigDecimal approvedAmount, BigDecimal actualAmount) {
        super("Repair order " + orderCode + ": actual cost " + actualAmount.toPlainString()
                + " EUR exceeds the approved quote of " + approvedAmount.toPlainString() + " EUR");
        this.approvedAmount = approvedAmount;
        this.actualAmount = actualAmount;
    }

    public BigDecimal getApprovedAmount() {
        return approvedAmount;
    }

    public BigDecimal getActualAmount() {
        return actualAmount;
    }
}

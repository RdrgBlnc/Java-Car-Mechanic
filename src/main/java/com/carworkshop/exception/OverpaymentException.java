package com.carworkshop.exception;

import java.math.BigDecimal;

/** A payment larger than what is still owed on the invoice (step C4). Mapped to 422. */
public class OverpaymentException extends BusinessRuleException {

    public OverpaymentException(String invoiceCode, BigDecimal amount, BigDecimal outstanding) {
        super("Payment of " + amount.toPlainString() + " EUR is more than the "
                + outstanding.toPlainString() + " EUR still owed on invoice " + invoiceCode);
    }

    public OverpaymentException(String message) {
        super(message);
    }
}

package com.carworkshop.exception;

/** Mechanic pay requested for an order that is not completed and invoiced (step D3). */
public class OrderNotEligibleForPaymentException extends BusinessRuleException {

    public OrderNotEligibleForPaymentException(String orderCode, String reason) {
        super("Repair order " + orderCode + " is not eligible for mechanic payment: " + reason);
    }
}

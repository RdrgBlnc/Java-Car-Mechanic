package com.carworkshop.exception;

/** A misconfigured payment rule, such as a negative rate or one above 100% (step D2). */
public class InvalidPaymentRuleException extends InvalidRequestException {

    public InvalidPaymentRuleException(String message) {
        super(message);
    }
}

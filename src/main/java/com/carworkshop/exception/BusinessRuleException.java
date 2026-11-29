package com.carworkshop.exception;

/** Base for "the request is valid but breaks a business rule" errors. Mapped to 422. */
public abstract class BusinessRuleException extends WorkshopException {

    protected BusinessRuleException(String message) {
        super(message);
    }
}

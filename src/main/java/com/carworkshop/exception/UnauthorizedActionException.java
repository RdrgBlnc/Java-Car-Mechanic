package com.carworkshop.exception;

/** A user acts outside their role, e.g. a bodywork technician editing an engine job. Mapped to 403. */
public class UnauthorizedActionException extends WorkshopException {

    public UnauthorizedActionException(String message) {
        super(message);
    }
}

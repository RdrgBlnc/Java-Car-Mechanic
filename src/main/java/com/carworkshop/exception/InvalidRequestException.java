package com.carworkshop.exception;

/** Input that is invalid for a business reason (past date, wrong owner...). Mapped to 400. */
public class InvalidRequestException extends WorkshopException {

    public InvalidRequestException(String message) {
        super(message);
    }
}

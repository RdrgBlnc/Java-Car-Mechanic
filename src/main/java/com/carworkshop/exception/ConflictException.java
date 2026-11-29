package com.carworkshop.exception;

/** Base for "the request clashes with the current state" errors. Mapped to 409 Conflict. */
public abstract class ConflictException extends WorkshopException {

    protected ConflictException(String message) {
        super(message);
    }
}

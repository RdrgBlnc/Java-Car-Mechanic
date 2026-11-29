package com.carworkshop.exception;

/** A unique value (licence plate, email, username...) is already in use. */
public class DuplicateResourceException extends ConflictException {

    public DuplicateResourceException(String resource, String field, String value) {
        super(resource + " with " + field + " '" + value + "' already exists");
    }
}

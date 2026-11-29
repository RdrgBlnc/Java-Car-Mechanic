package com.carworkshop.exception;

/** Base for "nothing has this ID" errors. Mapped to 404 Not Found. */
public abstract class ResourceNotFoundException extends WorkshopException {

    protected ResourceNotFoundException(String resource, String identifier) {
        super(resource + " not found: " + identifier);
    }
}

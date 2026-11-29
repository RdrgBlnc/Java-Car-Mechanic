package com.carworkshop.exception;

public class InvoiceNotFoundException extends ResourceNotFoundException {

    /** @param identifier the invoice code (INV-0001) or "for repair order RO-1001" */
    public InvoiceNotFoundException(String identifier) {
        super("Invoice", identifier);
    }
}

package com.carworkshop.exception;

public class RepairOrderNotFoundException extends ResourceNotFoundException {

    public RepairOrderNotFoundException(String orderCode) {
        super("Repair order", orderCode);
    }
}

package com.carworkshop.exception;

public class SparePartNotFoundException extends ResourceNotFoundException {

    public SparePartNotFoundException(String partCode) {
        super("Spare part", partCode);
    }
}

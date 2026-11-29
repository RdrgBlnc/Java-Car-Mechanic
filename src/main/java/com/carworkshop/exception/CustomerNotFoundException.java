package com.carworkshop.exception;

public class CustomerNotFoundException extends ResourceNotFoundException {

    public CustomerNotFoundException(String customerCode) {
        super("Customer", customerCode);
    }
}

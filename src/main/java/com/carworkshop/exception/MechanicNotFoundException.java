package com.carworkshop.exception;

public class MechanicNotFoundException extends ResourceNotFoundException {

    public MechanicNotFoundException(String mechanicCode) {
        super("Mechanic", mechanicCode);
    }
}

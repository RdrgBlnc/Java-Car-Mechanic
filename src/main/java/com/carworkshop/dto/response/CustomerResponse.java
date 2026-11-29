package com.carworkshop.dto.response;

import com.carworkshop.model.Customer;

import java.time.LocalDate;
import java.util.List;

public record CustomerResponse(
        String code,
        String firstName,
        String lastName,
        String phone,
        String email,
        String address,
        String notes,
        LocalDate registrationDate,
        List<VehicleResponse> vehicles
) {

    public static CustomerResponse from(Customer customer) {
        return new CustomerResponse(
                customer.getCode(),
                customer.getFirstName(),
                customer.getLastName(),
                customer.getPhone(),
                customer.getEmail(),
                customer.getAddress(),
                customer.getNotes(),
                customer.getRegistrationDate(),
                customer.getVehicles().stream().map(VehicleResponse::from).toList());
    }
}

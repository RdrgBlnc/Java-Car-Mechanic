package com.carworkshop.dto.response;

import com.carworkshop.model.Vehicle;

public record VehicleResponse(
        String code,
        String licensePlate,
        String brand,
        String model,
        int manufactureYear,
        int mileageKm,
        String vin,
        String customerCode,
        String customerName
) {

    public static VehicleResponse from(Vehicle vehicle) {
        return new VehicleResponse(
                vehicle.getCode(),
                vehicle.getLicensePlate(),
                vehicle.getBrand(),
                vehicle.getModel(),
                vehicle.getManufactureYear(),
                vehicle.getMileageKm(),
                vehicle.getVin(),
                vehicle.getCustomer().getCode(),
                vehicle.getCustomer().getFullName());
    }
}

package com.carworkshop.repository;

import com.carworkshop.model.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface VehicleRepository extends JpaRepository<Vehicle, Long> {

    Optional<Vehicle> findByCode(String code);

    /** Pass a normalised plate: Vehicle.normalizePlate(input). */
    Optional<Vehicle> findByLicensePlate(String licensePlate);

    boolean existsByLicensePlate(String licensePlate);

    List<Vehicle> findByCustomer_Code(String customerCode);
}

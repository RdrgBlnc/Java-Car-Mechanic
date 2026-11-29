package com.carworkshop.service;

import com.carworkshop.dto.request.VehicleRequest;
import com.carworkshop.dto.request.VehicleUpdateRequest;
import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.VehicleNotFoundException;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.VehicleRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** F1: vehicles belong to a customer and have a unique licence plate. */
@Service
@Transactional
public class VehicleService {

    static final String ENTITY_TYPE = "Vehicle";

    private final VehicleRepository vehicleRepository;
    private final CustomerService customerService;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;

    public VehicleService(VehicleRepository vehicleRepository, CustomerService customerService,
                          AuditService auditService, AccessPolicy accessPolicy) {
        this.vehicleRepository = vehicleRepository;
        this.customerService = customerService;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
    }

    public Vehicle registerVehicle(String customerCode, VehicleRequest request, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        Customer owner = customerService.getCustomer(customerCode);
        String plate = Vehicle.normalizePlate(request.licensePlate());
        if (vehicleRepository.existsByLicensePlate(plate)) {
            throw new DuplicateResourceException(ENTITY_TYPE, "licence plate", plate);
        }

        Vehicle vehicle = new Vehicle(owner, plate, request.brand(), request.model(),
                request.manufactureYear(), request.mileageKm(), request.vin());

        Vehicle saved = vehicleRepository.save(vehicle);
        saved.assignCode(BusinessCode.VEHICLE.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), performedBy);
        return saved;
    }

    /** Other services use this to load a vehicle: it never returns null. */
    @Transactional(readOnly = true)
    public Vehicle getVehicle(String code) {
        return vehicleRepository.findByCode(code)
                .orElseThrow(() -> new VehicleNotFoundException(code));
    }

    @Transactional(readOnly = true)
    public Vehicle findByLicensePlate(String plate) {
        String normalized = Vehicle.normalizePlate(plate);
        return vehicleRepository.findByLicensePlate(normalized)
                .orElseThrow(() -> new VehicleNotFoundException(normalized));
    }

    @Transactional(readOnly = true)
    public List<Vehicle> getVehiclesOfCustomer(String customerCode) {
        return customerService.getCustomer(customerCode).getVehicles();
    }

    public Vehicle updateVehicle(String code, VehicleUpdateRequest request, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        Vehicle vehicle = getVehicle(code);
        Map<String, Object> before = snapshot(vehicle);

        vehicle.updateMileage(request.mileageKm());
        vehicle.updateDetails(request.brand(), request.model(), request.manufactureYear(), request.vin());

        Map<String, Object> after = snapshot(vehicle);
        before.forEach((field, oldValue) -> {
            Object newValue = after.get(field);
            if (!AuditService.sameValue(oldValue, newValue)) {
                auditService.recordFieldChange(ENTITY_TYPE, code, field, oldValue, newValue, performedBy);
            }
        });
        return vehicle;
    }

    private static Map<String, Object> snapshot(Vehicle vehicle) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("brand", vehicle.getBrand());
        values.put("model", vehicle.getModel());
        values.put("manufactureYear", vehicle.getManufactureYear());
        values.put("mileageKm", vehicle.getMileageKm());
        values.put("vin", vehicle.getVin());
        return values;
    }
}

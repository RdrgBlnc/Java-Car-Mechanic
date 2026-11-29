package com.carworkshop.controller;

import com.carworkshop.dto.request.VehicleUpdateRequest;
import com.carworkshop.dto.response.VehicleResponse;
import com.carworkshop.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Vehicles are created under a customer: POST /api/customers/{code}/vehicles. */
@RestController
@RequestMapping("/api/vehicles")
public class VehicleController {

    private final VehicleService vehicleService;

    public VehicleController(VehicleService vehicleService) {
        this.vehicleService = vehicleService;
    }

    @GetMapping("/{code}")
    public VehicleResponse get(@PathVariable String code) {
        return VehicleResponse.from(vehicleService.getVehicle(code));
    }

    /** GET /api/vehicles?plate=1234-ABC */
    @GetMapping
    public VehicleResponse findByPlate(@RequestParam String plate) {
        return VehicleResponse.from(vehicleService.findByLicensePlate(plate));
    }

    @PutMapping("/{code}")
    public VehicleResponse update(@PathVariable String code, @Valid @RequestBody VehicleUpdateRequest request,
                                  @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return VehicleResponse.from(vehicleService.updateVehicle(code, request, user));
    }
}

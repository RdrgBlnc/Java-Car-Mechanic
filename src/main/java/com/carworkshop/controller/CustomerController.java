package com.carworkshop.controller;

import com.carworkshop.dto.request.CustomerRequest;
import com.carworkshop.dto.request.VehicleRequest;
import com.carworkshop.dto.response.CustomerResponse;
import com.carworkshop.dto.response.VehicleResponse;
import com.carworkshop.service.CustomerService;
import com.carworkshop.service.VehicleService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** Thin controller: no business rules here, only HTTP <-> service. */
@RestController
@RequestMapping("/api/customers")
public class CustomerController {

    private final CustomerService customerService;
    private final VehicleService vehicleService;

    public CustomerController(CustomerService customerService, VehicleService vehicleService) {
        this.customerService = customerService;
        this.vehicleService = vehicleService;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public CustomerResponse register(@Valid @RequestBody CustomerRequest request,
                                     @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return CustomerResponse.from(customerService.registerCustomer(request, user));
    }

    /** GET /api/customers?search=smith  (no search = all customers) */
    @GetMapping
    public List<CustomerResponse> search(@RequestParam(required = false) String search) {
        return customerService.searchCustomers(search).stream().map(CustomerResponse::from).toList();
    }

    @GetMapping("/{code}")
    public CustomerResponse get(@PathVariable String code) {
        return CustomerResponse.from(customerService.getCustomer(code));
    }

    @PutMapping("/{code}")
    public CustomerResponse update(@PathVariable String code, @Valid @RequestBody CustomerRequest request,
                                   @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return CustomerResponse.from(customerService.updateCustomer(code, request, user));
    }

    @PostMapping("/{code}/vehicles")
    @ResponseStatus(HttpStatus.CREATED)
    public VehicleResponse addVehicle(@PathVariable String code, @Valid @RequestBody VehicleRequest request,
                                      @RequestHeader(value = ApiHeaders.CURRENT_USER, defaultValue = ApiHeaders.DEFAULT_USER) String user) {
        return VehicleResponse.from(vehicleService.registerVehicle(code, request, user));
    }

    @GetMapping("/{code}/vehicles")
    public List<VehicleResponse> getVehicles(@PathVariable String code) {
        return vehicleService.getVehiclesOfCustomer(code).stream().map(VehicleResponse::from).toList();
    }
}

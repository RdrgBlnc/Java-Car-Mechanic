package com.carworkshop.service;

import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.dto.request.VehicleUpdateRequest;
import com.carworkshop.exception.CustomerNotFoundException;
import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Vehicle;
import com.carworkshop.repository.VehicleRepository;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class VehicleServiceTest {

    @Mock
    VehicleRepository vehicleRepository;

    @Mock
    CustomerService customerService;

    @Mock
    AuditService auditService;

    @Mock
    AccessPolicy accessPolicy;

    VehicleService vehicleService;

    @BeforeEach
    void setUp() {
        vehicleService = new VehicleService(vehicleRepository, customerService, auditService, accessPolicy);
    }

    @Test
    void registerVehicle_normalisesPlateAndLinksVehicleToCustomer() {
        // Arrange
        Customer customer = TestData.customer();
        when(customerService.getCustomer("CUS-0001")).thenReturn(customer);
        when(vehicleRepository.existsByLicensePlate("1234ABC")).thenReturn(false);
        when(vehicleRepository.save(any(Vehicle.class))).thenAnswer(TestData.saveWithId(3L));

        // Act
        Vehicle result = vehicleService.registerVehicle("CUS-0001", TestData.vehicleRequest("1234-abc"), "reception1");

        // Assert
        assertEquals("1234ABC", result.getLicensePlate());
        assertEquals("VEH-0003", result.getCode());
        assertTrue(customer.getVehicles().contains(result));
        verify(auditService).recordCreation("Vehicle", "VEH-0003", "reception1");
    }

    @Test
    void registerVehicle_rejectsPlateThatIsAlreadyRegistered() {
        when(customerService.getCustomer("CUS-0001")).thenReturn(TestData.customer());
        when(vehicleRepository.existsByLicensePlate("1234ABC")).thenReturn(true);

        assertThrows(DuplicateResourceException.class,
                () -> vehicleService.registerVehicle("CUS-0001", TestData.vehicleRequest("1234 ABC"), "reception1"));
        verify(vehicleRepository, never()).save(any());
    }

    @Test
    void registerVehicle_throwsWhenCustomerDoesNotExist() {
        when(customerService.getCustomer("CUS-0404")).thenThrow(new CustomerNotFoundException("CUS-0404"));

        assertThrows(CustomerNotFoundException.class,
                () -> vehicleService.registerVehicle("CUS-0404", TestData.vehicleRequest("1234ABC"), "reception1"));
        verifyNoInteractions(vehicleRepository);
    }

    @Test
    void updateVehicle_rejectsMileageLowerThanCurrent() {
        // Arrange: the vehicle has 85,000 km
        Vehicle vehicle = TestData.vehicle(TestData.customer());
        when(vehicleRepository.findByCode("VEH-0001")).thenReturn(Optional.of(vehicle));
        VehicleUpdateRequest request = new VehicleUpdateRequest("Seat", "Leon", 2019, 80_000, null);

        // Act + Assert
        assertThrows(InvalidRequestException.class,
                () -> vehicleService.updateVehicle("VEH-0001", request, "reception1"));
        assertEquals(85_000, vehicle.getMileageKm());
        verifyNoInteractions(auditService);
    }

    @Test
    void updateVehicle_auditsNewMileage() {
        Vehicle vehicle = TestData.vehicle(TestData.customer());
        when(vehicleRepository.findByCode("VEH-0001")).thenReturn(Optional.of(vehicle));
        VehicleUpdateRequest request = new VehicleUpdateRequest("Seat", "Leon", 2019, 90_000, null);

        vehicleService.updateVehicle("VEH-0001", request, "reception1");

        assertEquals(90_000, vehicle.getMileageKm());
        verify(auditService).recordFieldChange("Vehicle", "VEH-0001", "mileageKm", 85_000, 90_000, "reception1");
    }

    @Test
    void updateVehicle_isForbiddenForUsersWithoutFrontDeskRole() {
        when(accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN))
                .thenThrow(new UnauthorizedActionException("not allowed"));
        VehicleUpdateRequest request = new VehicleUpdateRequest("Seat", "Leon", 2019, 90_000, null);

        assertThrows(UnauthorizedActionException.class,
                () -> vehicleService.updateVehicle("VEH-0001", request, "parts1"));
        verifyNoInteractions(vehicleRepository, auditService);
    }
}

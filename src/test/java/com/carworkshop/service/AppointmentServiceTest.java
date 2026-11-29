package com.carworkshop.service;

import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.dto.request.RescheduleRequest;
import com.carworkshop.exception.AppointmentConflictException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.AppointmentStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.repository.AppointmentRepository;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AppointmentServiceTest {

    /** Tomorrow (2 Dec 2026) at 10:00. "Now" is 1 Dec 2026 at 09:00. */
    static final LocalDateTime TOMORROW_10AM = TestData.NOW.plusDays(1).withHour(10);

    @Mock
    AppointmentRepository appointmentRepository;

    @Mock
    CustomerService customerService;

    @Mock
    VehicleService vehicleService;

    @Mock
    MechanicService mechanicService;

    @Mock
    AuditService auditService;

    @Mock
    AccessPolicy accessPolicy;

    @Captor
    ArgumentCaptor<Collection<AppointmentStatus>> statusCaptor;

    AppointmentService appointmentService;
    Customer customer;
    Vehicle vehicle;
    Mechanic mechanic;

    @BeforeEach
    void setUp() {
        appointmentService = new AppointmentService(appointmentRepository, customerService, vehicleService,
                mechanicService, auditService, accessPolicy, TestData.fixedClock());
        customer = TestData.customer();
        vehicle = TestData.vehicle(customer);
        mechanic = TestData.mechanic(Specialty.ENGINE);
    }

    private void givenCustomerVehicleAndMechanicExist() {
        when(customerService.getCustomer("CUS-0001")).thenReturn(customer);
        when(vehicleService.getVehicle("VEH-0001")).thenReturn(vehicle);
        when(mechanicService.getMechanic("MEC-001")).thenReturn(mechanic);
    }

    private void givenMechanicAlreadyHas(Appointment... existing) {
        when(appointmentRepository.findByMechanic_CodeAndStatusInAndStartTimeBetween(
                eq("MEC-001"), anyCollection(), any(LocalDateTime.class), any(LocalDateTime.class)))
                .thenReturn(List.of(existing));
    }

    private Appointment existingAppointment(long id, LocalDateTime start, int minutes) {
        return TestData.appointment(id, customer, vehicle, mechanic, start, minutes);
    }

    // ---------- Booking ----------

    @Test
    void bookAppointment_savesPendingAppointmentWhenSlotIsFree() {
        // Arrange
        givenCustomerVehicleAndMechanicExist();
        givenMechanicAlreadyHas();
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(TestData.saveWithId(1L));

        // Act
        Appointment result = appointmentService.bookAppointment(
                TestData.appointmentRequest(TOMORROW_10AM, 60), "reception1");

        // Assert
        assertEquals("APT-1001", result.getCode());
        assertEquals(AppointmentStatus.PENDING, result.getStatus());
        assertEquals(TOMORROW_10AM.plusHours(1), result.getEndTime());
        verify(auditService).recordCreation("Appointment", "APT-1001", "reception1");
    }

    @Test
    void bookAppointment_rejectsOverlapWithSameMechanic() {
        // Arrange: mechanic is busy 10:00-11:00, new request is 10:30-11:30
        givenCustomerVehicleAndMechanicExist();
        givenMechanicAlreadyHas(existingAppointment(5L, TOMORROW_10AM, 60));

        // Act + Assert
        AppointmentConflictException ex = assertThrows(AppointmentConflictException.class,
                () -> appointmentService.bookAppointment(
                        TestData.appointmentRequest(TOMORROW_10AM.plusMinutes(30), 60), "reception1"));
        assertEquals("APT-1005", ex.getConflictingAppointmentCode());
        verify(appointmentRepository, never()).save(any());
    }

    @Test
    void bookAppointment_allowsSlotStartingExactlyWhenPreviousOneEnds() {
        // Arrange: mechanic is busy 10:00-11:00, new request is 11:00-12:00
        givenCustomerVehicleAndMechanicExist();
        givenMechanicAlreadyHas(existingAppointment(5L, TOMORROW_10AM, 60));
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(TestData.saveWithId(6L));

        // Act
        Appointment result = appointmentService.bookAppointment(
                TestData.appointmentRequest(TOMORROW_10AM.plusHours(1), 60), "reception1");

        // Assert
        assertEquals(TOMORROW_10AM.plusHours(1), result.getStartTime());
    }

    @Test
    void bookAppointment_checksConflictsOnlyAgainstPendingAndConfirmed() {
        // Arrange
        givenCustomerVehicleAndMechanicExist();
        givenMechanicAlreadyHas();
        when(appointmentRepository.save(any(Appointment.class))).thenAnswer(TestData.saveWithId(1L));

        // Act
        appointmentService.bookAppointment(TestData.appointmentRequest(TOMORROW_10AM, 60), "reception1");

        // Assert: cancelled, missed and completed appointments do not block the slot
        verify(appointmentRepository).findByMechanic_CodeAndStatusInAndStartTimeBetween(
                eq("MEC-001"), statusCaptor.capture(), any(LocalDateTime.class), any(LocalDateTime.class));
        assertThat(statusCaptor.getValue())
                .containsExactlyInAnyOrder(AppointmentStatus.PENDING, AppointmentStatus.CONFIRMED);
    }

    @Test
    void bookAppointment_rejectsStartTimeInThePast() {
        givenCustomerVehicleAndMechanicExist();

        assertThrows(InvalidRequestException.class,
                () -> appointmentService.bookAppointment(
                        TestData.appointmentRequest(TestData.NOW.minusHours(1), 60), "reception1"));
        verifyNoInteractions(appointmentRepository);
    }

    @Test
    void bookAppointment_rejectsVehicleOwnedByAnotherCustomer() {
        // Arrange: VEH-0001 belongs to Mary Jones, not to John Smith
        Customer mary = TestData.customer(2L, "Mary", "Jones", "mary@example.com");
        Vehicle marysCar = TestData.vehicle(2L, mary, "5678DEF");
        when(customerService.getCustomer("CUS-0001")).thenReturn(customer);
        when(vehicleService.getVehicle("VEH-0001")).thenReturn(marysCar);
        when(mechanicService.getMechanic("MEC-001")).thenReturn(mechanic);

        // Act + Assert
        assertThrows(InvalidRequestException.class,
                () -> appointmentService.bookAppointment(
                        TestData.appointmentRequest(TOMORROW_10AM, 60), "reception1"));
        verifyNoInteractions(appointmentRepository);
    }

    @Test
    void bookAppointment_rejectsInactiveMechanic() {
        givenCustomerVehicleAndMechanicExist();
        mechanic.deactivate();

        assertThrows(InvalidRequestException.class,
                () -> appointmentService.bookAppointment(
                        TestData.appointmentRequest(TOMORROW_10AM, 60), "reception1"));
        verifyNoInteractions(appointmentRepository);
    }

    // ---------- Rescheduling ----------

    @Test
    void reschedule_doesNotConflictWithItself() {
        // Arrange: moving 10:00-11:00 to 10:30-11:30 overlaps only with its own old slot
        Appointment appointment = existingAppointment(1L, TOMORROW_10AM, 60);
        when(appointmentRepository.findByCode("APT-1001")).thenReturn(Optional.of(appointment));
        givenMechanicAlreadyHas(appointment);
        LocalDateTime newStart = TOMORROW_10AM.plusMinutes(30);

        // Act
        Appointment result = appointmentService.reschedule("APT-1001", new RescheduleRequest(newStart, 60), "reception1");

        // Assert
        assertEquals(newStart, result.getStartTime());
        verify(auditService).recordFieldChange("Appointment", "APT-1001", "startTime",
                TOMORROW_10AM, newStart, "reception1");
    }

    @Test
    void reschedule_rejectsCancelledAppointment() {
        Appointment appointment = existingAppointment(1L, TOMORROW_10AM, 60);
        appointment.changeStatus(AppointmentStatus.CANCELLED);
        when(appointmentRepository.findByCode("APT-1001")).thenReturn(Optional.of(appointment));

        assertThrows(InvalidStatusTransitionException.class,
                () -> appointmentService.reschedule("APT-1001",
                        new RescheduleRequest(TOMORROW_10AM.plusDays(1), 60), "reception1"));
        verify(appointmentRepository, never())
                .findByMechanic_CodeAndStatusInAndStartTimeBetween(any(), any(), any(), any());
    }

    // ---------- Status changes ----------

    @Test
    void cancel_changesStatusAndRecordsAudit() {
        Appointment appointment = existingAppointment(1L, TOMORROW_10AM, 60);
        when(appointmentRepository.findByCode("APT-1001")).thenReturn(Optional.of(appointment));

        Appointment result = appointmentService.cancel("APT-1001", "reception1");

        assertEquals(AppointmentStatus.CANCELLED, result.getStatus());
        verify(auditService).recordStatusChange("Appointment", "APT-1001",
                AppointmentStatus.PENDING, AppointmentStatus.CANCELLED, "reception1");
    }

    @Test
    void complete_rejectsAppointmentThatWasNeverConfirmed() {
        // Arrange: started 2 hours ago but still PENDING
        Appointment appointment = existingAppointment(1L, TestData.NOW.minusHours(2), 60);
        when(appointmentRepository.findByCode("APT-1001")).thenReturn(Optional.of(appointment));

        assertThrows(InvalidStatusTransitionException.class,
                () -> appointmentService.complete("APT-1001", "mechanic1"));
        assertEquals(AppointmentStatus.PENDING, appointment.getStatus());
    }

    @Test
    void markMissed_rejectsAppointmentThatHasNotStartedYet() {
        Appointment appointment = existingAppointment(1L, TOMORROW_10AM, 60);
        appointment.changeStatus(AppointmentStatus.CONFIRMED);
        when(appointmentRepository.findByCode("APT-1001")).thenReturn(Optional.of(appointment));

        assertThrows(InvalidRequestException.class,
                () -> appointmentService.markMissed("APT-1001", "reception1"));
        assertEquals(AppointmentStatus.CONFIRMED, appointment.getStatus());
    }

    // ---------- Permissions ----------

    @Test
    void bookAppointment_isForbiddenForUsersWithoutFrontDeskRole() {
        when(accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN))
                .thenThrow(new UnauthorizedActionException("User 'finance1' (FINANCE) is not allowed to do this"));

        assertThrows(UnauthorizedActionException.class,
                () -> appointmentService.bookAppointment(TestData.appointmentRequest(TOMORROW_10AM, 60), "finance1"));
        verifyNoInteractions(appointmentRepository, customerService, auditService);
    }
}

package com.carworkshop.service.notification;

import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.Customer;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.NotificationType;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.NotificationLogRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.service.AppointmentService;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.Duration;
import java.util.List;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** F4: appointment reminders and "car ready" notices. "Now" is 1 Dec 2026, 09:00. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class NotificationServiceTest {

    @Mock NotificationDispatcher dispatcher;
    @Mock AppointmentService appointmentService;
    @Mock NotificationLogRepository notificationLogRepository;
    @Mock AccessPolicy accessPolicy;

    private NotificationService service;
    private Customer customer;
    private Vehicle vehicle;
    private Mechanic mechanic;

    @BeforeEach
    void setUp() {
        service = new NotificationService(dispatcher, appointmentService, notificationLogRepository,
                accessPolicy, TestData.fixedClock(), Duration.ofHours(24));
        customer = TestData.customer();
        vehicle = TestData.vehicle(customer);
        mechanic = TestData.mechanic(Specialty.ENGINE);
        when(dispatcher.dispatch(any())).thenReturn(true);
    }

    private Appointment appointmentAt(long id, int hoursFromNow) {
        return TestData.appointment(id, customer, vehicle, mechanic, NOW.plusHours(hoursFromNow), 60);
    }

    @Test
    void remindersLookAtTheNext24Hours() {
        service.sendAppointmentReminders();

        verify(appointmentService).getUpcomingActiveAppointments(NOW, NOW.plusHours(24));
    }

    @Test
    void eachUpcomingAppointmentGetsAReminder() {
        when(appointmentService.getUpcomingActiveAppointments(any(), any()))
                .thenReturn(List.of(appointmentAt(1L, 2), appointmentAt(2L, 20)));

        int sent = service.sendAppointmentReminders();

        assertThat(sent).isEqualTo(2);
        verify(dispatcher, times(2)).dispatch(any());
    }

    @Test
    void reminderMessageNamesTheCustomerCarAndTime() {
        Appointment appointment = TestData.appointment(1L, customer, vehicle, mechanic,
                NOW.plusDays(1).withHour(10), 60);

        Notification reminder = NotificationService.appointmentReminder(appointment);

        assertThat(reminder.type()).isEqualTo(NotificationType.APPOINTMENT_REMINDER);
        assertThat(reminder.contact()).isEqualTo("john@example.com");
        assertThat(reminder.message())
                .contains("John Smith")
                .contains("02/12/2026 at 10:00")
                .contains("Seat Leon (1234ABC)")
                .contains("APT-1001");
    }

    @Test
    void reschedulingGivesTheAppointmentANewReminderReference() {
        Appointment appointment = appointmentAt(1L, 2);
        String before = NotificationService.appointmentReminder(appointment).referenceCode();

        appointment.reschedule(NOW.plusHours(5), 60);
        String after = NotificationService.appointmentReminder(appointment).referenceCode();

        assertThat(before).isEqualTo("APT-1001@2026-12-01T11:00");
        assertThat(after).isNotEqualTo(before);
    }

    @Test
    void alreadySentRemindersAreNotCounted() {
        when(appointmentService.getUpcomingActiveAppointments(any(), any()))
                .thenReturn(List.of(appointmentAt(1L, 2), appointmentAt(2L, 3)));
        when(dispatcher.dispatch(any())).thenReturn(false, true);

        assertThat(service.sendAppointmentReminders()).isEqualTo(1);
    }

    @Test
    void carReadyNoticeIsSentForTheOrder() {
        RepairOrder order = TestData.repairOrder(vehicle);

        assertThat(service.notifyCarReady(order)).isTrue();

        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(dispatcher).dispatch(captor.capture());
        assertThat(captor.getValue().type()).isEqualTo(NotificationType.CAR_READY);
        assertThat(captor.getValue().referenceCode()).isEqualTo("RO-1001");
        assertThat(captor.getValue().message()).contains("ready for pickup").contains("Seat Leon (1234ABC)");
    }

    @Test
    void notificationFailureNeverReachesTheCaller() {
        when(dispatcher.dispatch(any())).thenThrow(new IllegalStateException("database down"));

        assertThat(service.notifyCarReady(TestData.repairOrder(vehicle))).isFalse();
    }

    @Test
    void customerWithoutEmailIsContactedByPhone() {
        Customer noEmail = TestData.customer(2L, "Ana", "Lopez", null);
        Vehicle car = TestData.vehicle(2L, noEmail, "5678DEF");

        Notification notice = NotificationService.carReady(TestData.repairOrder(2L, car));

        assertThat(notice.contact()).isEqualTo("+34 600 000 000");
    }

    @Test
    void onlyReceptionOrAdminCanTriggerRemindersManually() {
        when(accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN))
                .thenThrow(new UnauthorizedActionException("not allowed"));

        assertThatThrownBy(() -> service.sendAppointmentRemindersNow())
                .isInstanceOf(UnauthorizedActionException.class);
        verify(appointmentService, never()).getUpcomingActiveAppointments(any(), any());
    }
}

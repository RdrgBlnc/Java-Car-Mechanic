package com.carworkshop.repository;

import com.carworkshop.model.Appointment;
import com.carworkshop.model.enums.AppointmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface AppointmentRepository extends JpaRepository<Appointment, Long> {

    Optional<Appointment> findByCode(String code);

    /** Candidates for the conflict check: the service then filters the real overlaps. */
    List<Appointment> findByMechanic_CodeAndStatusInAndStartTimeBetween(
            String mechanicCode, Collection<AppointmentStatus> statuses,
            LocalDateTime from, LocalDateTime to);

    List<Appointment> findByStartTimeBetweenOrderByStartTimeAsc(LocalDateTime from, LocalDateTime to);

    List<Appointment> findByMechanic_CodeAndStartTimeBetweenOrderByStartTimeAsc(
            String mechanicCode, LocalDateTime from, LocalDateTime to);

    List<Appointment> findByCustomer_CodeOrderByStartTimeDesc(String customerCode);

    /** For reminders (step B6): active appointments that start in a time window. */
    List<Appointment> findByStatusInAndStartTimeBetween(
            Collection<AppointmentStatus> statuses, LocalDateTime from, LocalDateTime to);
}

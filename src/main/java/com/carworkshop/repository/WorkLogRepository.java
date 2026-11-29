package com.carworkshop.repository;

import com.carworkshop.model.WorkLog;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface WorkLogRepository extends JpaRepository<WorkLog, Long> {

    List<WorkLog> findByJob_RepairOrder_CodeOrderByWorkDateAscIdAsc(String orderCode);

    List<WorkLog> findByJob_IdOrderByWorkDateAscIdAsc(Long jobId);

    /** A mechanic's hours in a period (timesheet / pay). */
    List<WorkLog> findByMechanic_CodeAndWorkDateBetweenOrderByWorkDateAsc(String mechanicCode,
                                                                          LocalDate from, LocalDate to);
}

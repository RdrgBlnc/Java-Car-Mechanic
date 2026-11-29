package com.carworkshop.repository;

import com.carworkshop.model.RepairJob;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RepairJobRepository extends JpaRepository<RepairJob, Long> {

    /** A job, checked to belong to the given order (stops editing a job through the wrong order URL). */
    Optional<RepairJob> findByIdAndRepairOrder_Code(Long id, String orderCode);

    List<RepairJob> findByRepairOrder_CodeOrderByIdAsc(String orderCode);

    List<RepairJob> findByMechanics_CodeOrderByIdAsc(String mechanicCode);
}

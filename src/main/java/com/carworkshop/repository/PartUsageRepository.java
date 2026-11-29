package com.carworkshop.repository;

import com.carworkshop.model.PartUsage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PartUsageRepository extends JpaRepository<PartUsage, Long> {

    /** All part lines of an order, across its jobs. */
    List<PartUsage> findByJob_RepairOrder_IdOrderByIdAsc(Long repairOrderId);

    List<PartUsage> findByJob_IdOrderByIdAsc(Long jobId);

    Optional<PartUsage> findByIdAndJob_Id(Long id, Long jobId);
}

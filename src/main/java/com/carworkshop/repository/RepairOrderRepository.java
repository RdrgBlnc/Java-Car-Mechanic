package com.carworkshop.repository;

import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.RepairOrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface RepairOrderRepository extends JpaRepository<RepairOrder, Long> {

    Optional<RepairOrder> findByCode(String code);

    List<RepairOrder> findByVehicle_CodeOrderByOpenedAtDesc(String vehicleCode);

    List<RepairOrder> findByVehicle_Customer_CodeOrderByOpenedAtDesc(String customerCode);

    List<RepairOrder> findByStatusOrderByOpenedAtAsc(RepairOrderStatus status);

    /** Open orders for the dashboard (C6), or completed + invoiced for mechanic pay (F7). */
    List<RepairOrder> findByStatusInOrderByOpenedAtAsc(Collection<RepairOrderStatus> statuses);

    /** A vehicle should not have two active orders at once. */
    boolean existsByVehicle_IdAndStatusIn(Long vehicleId, Collection<RepairOrderStatus> statuses);

    Optional<RepairOrder> findFirstByVehicle_IdAndStatusIn(Long vehicleId, Collection<RepairOrderStatus> statuses);

    /** Orders a mechanic is assigned to (through any of the jobs). */
    List<RepairOrder> findDistinctByJobs_Mechanics_CodeOrderByOpenedAtDesc(String mechanicCode);

    /** For the "car ready" notice (F4): orders completed in a time window. */
    List<RepairOrder> findByStatusAndCompletedAtBetween(RepairOrderStatus status,
                                                        LocalDateTime from, LocalDateTime to);

    /** Mechanic pay (F7): completed and invoiced orders whose work was completed in a period. */
    List<RepairOrder> findByStatusInAndCompletedAtBetweenOrderByCompletedAtAsc(Collection<RepairOrderStatus> statuses,
                                                                              LocalDateTime from, LocalDateTime to);
}

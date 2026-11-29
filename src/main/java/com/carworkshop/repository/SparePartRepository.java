package com.carworkshop.repository;

import com.carworkshop.model.SparePart;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.util.List;
import java.util.Optional;

public interface SparePartRepository extends JpaRepository<SparePart, Long> {

    Optional<SparePart> findByCode(String code);

    /** Pass a normalised part number: SparePart.normalizePartNumber(input). */
    boolean existsByPartNumber(String partNumber);

    List<SparePart> findByActiveTrueOrderByNameAsc();

    List<SparePart> findByActiveTrueAndNameContainingIgnoreCaseOrderByNameAsc(String name);

    /** Active parts whose available quantity (stock - reserved) is at or below the reorder level. */
    @Query("""
            SELECT p FROM SparePart p
            WHERE p.active = true AND (p.stockQuantity - p.reservedQuantity) <= p.reorderLevel
            ORDER BY p.name
            """)
    List<SparePart> findLowStock();
}

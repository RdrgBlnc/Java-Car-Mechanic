package com.carworkshop.repository;

import com.carworkshop.model.Quote;
import com.carworkshop.model.enums.QuoteStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface QuoteRepository extends JpaRepository<Quote, Long> {

    Optional<Quote> findByCode(String code);

    /** Newest first. */
    List<Quote> findByRepairOrder_IdOrderByIdDesc(Long repairOrderId);

    Optional<Quote> findFirstByRepairOrder_IdAndStatus(Long repairOrderId, QuoteStatus status);

    List<Quote> findByRepairOrder_IdAndStatusIn(Long repairOrderId, Collection<QuoteStatus> statuses);
}

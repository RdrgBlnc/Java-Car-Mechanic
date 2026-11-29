package com.carworkshop.repository;

import com.carworkshop.model.Invoice;
import com.carworkshop.model.enums.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InvoiceRepository extends JpaRepository<Invoice, Long> {

    Optional<Invoice> findByCode(String code);

    Optional<Invoice> findByRepairOrder_Id(Long repairOrderId);

    boolean existsByRepairOrder_Id(Long repairOrderId);

    List<Invoice> findAllByOrderByIssuedAtDesc();

    /** Oldest first, so the longest-unpaid invoices come first. */
    List<Invoice> findByStatusInOrderByIssuedAtAsc(Collection<PaymentStatus> statuses);
}

package com.carworkshop.repository;

import com.carworkshop.model.Customer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface CustomerRepository extends JpaRepository<Customer, Long> {

    Optional<Customer> findByCode(String code);

    boolean existsByEmailIgnoreCase(String email);

    List<Customer> findAllByOrderByLastNameAscFirstNameAsc();

    /** Matches the term against code, full name, email or phone (case-insensitive). */
    @Query("""
            SELECT c FROM Customer c
            WHERE LOWER(c.code) LIKE LOWER(CONCAT('%', :term, '%'))
               OR LOWER(CONCAT(c.firstName, ' ', c.lastName)) LIKE LOWER(CONCAT('%', :term, '%'))
               OR LOWER(c.email) LIKE LOWER(CONCAT('%', :term, '%'))
               OR c.phone LIKE CONCAT('%', :term, '%')
            ORDER BY c.lastName, c.firstName
            """)
    List<Customer> search(@Param("term") String term);
}

package com.carworkshop.repository;

import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.Specialty;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MechanicRepository extends JpaRepository<Mechanic, Long> {

    Optional<Mechanic> findByCode(String code);

    List<Mechanic> findByActiveTrueOrderByLastNameAsc();

    List<Mechanic> findBySpecialtyAndActiveTrueOrderByLastNameAsc(Specialty specialty);

    /** Finds the mechanic linked to a login (useful for step B2, current user). */
    Optional<Mechanic> findByUser_Username(String username);
}

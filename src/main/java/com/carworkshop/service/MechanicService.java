package com.carworkshop.service;

import com.carworkshop.dto.request.MechanicRequest;
import com.carworkshop.exception.MechanicNotFoundException;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;

/**
 * Maintains the list of mechanics (the receptionist/admin "maintains specialists").
 * Reading is open to everybody. Register / deactivate: RECEPTIONIST or ADMIN.
 * Hourly rate: FINANCE or ADMIN, because it drives labour costs and mechanic pay.
 */
@Service
@Transactional
public class MechanicService {

    static final String ENTITY_TYPE = "Mechanic";

    private final MechanicRepository mechanicRepository;
    private final AuditService auditService;
    private final AccessPolicy accessPolicy;

    public MechanicService(MechanicRepository mechanicRepository, AuditService auditService,
                           AccessPolicy accessPolicy) {
        this.mechanicRepository = mechanicRepository;
        this.auditService = auditService;
        this.accessPolicy = accessPolicy;
    }

    public Mechanic registerMechanic(MechanicRequest request, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        Mechanic mechanic = new Mechanic(request.firstName(), request.lastName(),
                request.specialty(), request.hourlyRate());
        Mechanic saved = mechanicRepository.save(mechanic);
        saved.assignCode(BusinessCode.MECHANIC.format(saved.getId()));
        auditService.recordCreation(ENTITY_TYPE, saved.getCode(), performedBy);
        return saved;
    }

    /** Other services use this to load a mechanic: it never returns null. */
    @Transactional(readOnly = true)
    public Mechanic getMechanic(String code) {
        return mechanicRepository.findByCode(code)
                .orElseThrow(() -> new MechanicNotFoundException(code));
    }

    /** Active mechanics, optionally only one specialty (null = all). */
    @Transactional(readOnly = true)
    public List<Mechanic> listActiveMechanics(Specialty specialty) {
        if (specialty == null) {
            return mechanicRepository.findByActiveTrueOrderByLastNameAsc();
        }
        return mechanicRepository.findBySpecialtyAndActiveTrueOrderByLastNameAsc(specialty);
    }

    /** The hourly rate affects costs, so every change is audited. */
    public Mechanic changeHourlyRate(String code, BigDecimal newRate, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.FINANCE, UserRole.ADMIN);
        Mechanic mechanic = getMechanic(code);
        BigDecimal oldRate = mechanic.getHourlyRate();
        mechanic.changeHourlyRate(newRate);
        auditService.recordFieldChange(ENTITY_TYPE, code, "hourlyRate", oldRate, mechanic.getHourlyRate(), performedBy);
        return mechanic;
    }

    public Mechanic deactivateMechanic(String code, String performedBy) {
        accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN);
        Mechanic mechanic = getMechanic(code);
        if (mechanic.isActive()) {
            mechanic.deactivate();
            auditService.recordFieldChange(ENTITY_TYPE, code, "active", true, false, performedBy);
        }
        return mechanic;
    }
}

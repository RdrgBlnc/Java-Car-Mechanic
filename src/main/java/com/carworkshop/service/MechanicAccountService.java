package com.carworkshop.service;

import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.UserNotFoundException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.security.AccessPolicy;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Locale;

/**
 * Links a mechanic to the user account they work with (step B2/B4). Without this link,
 * AccessPolicy cannot know the specialty of the user in the X-User-Id header. ADMIN only.
 */
@Service
@Transactional
public class MechanicAccountService {

    private final MechanicService mechanicService;
    private final MechanicRepository mechanicRepository;
    private final AppUserRepository appUserRepository;
    private final AccessPolicy accessPolicy;
    private final AuditService auditService;

    public MechanicAccountService(MechanicService mechanicService, MechanicRepository mechanicRepository,
                                  AppUserRepository appUserRepository, AccessPolicy accessPolicy,
                                  AuditService auditService) {
        this.mechanicService = mechanicService;
        this.mechanicRepository = mechanicRepository;
        this.appUserRepository = appUserRepository;
        this.accessPolicy = accessPolicy;
        this.auditService = auditService;
    }

    public Mechanic linkUser(String mechanicCode, String username) {
        AppUser admin = accessPolicy.requireAnyRole(UserRole.ADMIN);
        Mechanic mechanic = mechanicService.getMechanic(mechanicCode);
        String cleanUsername = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        AppUser user = appUserRepository.findByUsername(cleanUsername)
                .orElseThrow(() -> new UserNotFoundException(cleanUsername));
        mechanicRepository.findByUser_Username(cleanUsername)
                .filter(other -> !other.getCode().equals(mechanic.getCode()))
                .ifPresent(other -> {
                    throw new DuplicateResourceException("Mechanic", "user", cleanUsername);
                });
        String previous = mechanic.getUser() == null ? null : mechanic.getUser().getUsername();
        mechanic.linkUser(user); // only users with role MECHANIC (400 otherwise)
        auditService.recordFieldChange(MechanicService.ENTITY_TYPE, mechanic.getCode(), "user",
                previous, user.getUsername(), admin.getUsername());
        return mechanic;
    }
}

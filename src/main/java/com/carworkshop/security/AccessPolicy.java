package com.carworkshop.security;

import com.carworkshop.controller.ApiHeaders;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.MechanicRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

/**
 * Answers "may the current user do this?". Every check that fails throws
 * {@link UnauthorizedActionException}, which the GlobalExceptionHandler turns into a 403.
 *
 * Rules:
 * <ul>
 *   <li>Protected actions need a known, active user ({@code X-User-Id} must match an AppUser).</li>
 *   <li>Each action lists the roles allowed to do it; ADMIN is not allowed automatically.</li>
 *   <li>A MECHANIC can only work on jobs of their own specialty (step B4), through the
 *       Mechanic record linked to their user account.</li>
 * </ul>
 */
@Service
@Transactional(readOnly = true)
public class AccessPolicy {

    private static final Logger log = LoggerFactory.getLogger(AccessPolicy.class);

    private final UserContext userContext;
    private final AppUserRepository appUserRepository;
    private final MechanicRepository mechanicRepository;

    public AccessPolicy(UserContext userContext, AppUserRepository appUserRepository,
                        MechanicRepository mechanicRepository) {
        this.userContext = userContext;
        this.appUserRepository = appUserRepository;
        this.mechanicRepository = mechanicRepository;
    }

    public String currentUsername() {
        return userContext.currentUsername();
    }

    /** The current user's account. Fails when nobody is identified, the user is unknown or inactive. */
    public AppUser requireCurrentUser() {
        String username = userContext.currentUsername();
        if (userContext.isSystem()) {
            throw deny("This action requires a user: sign in on the web pages or send the "
                    + ApiHeaders.CURRENT_USER + " header");
        }
        AppUser user = appUserRepository.findByUsername(username)
                .orElseThrow(() -> deny("Unknown user '" + username + "'"));
        if (!user.isActive()) {
            throw deny("User '" + username + "' is deactivated");
        }
        return user;
    }

    /** The current user, checked to have one of the given roles. */
    public AppUser requireAnyRole(UserRole... allowedRoles) {
        AppUser user = requireCurrentUser();
        Set<UserRole> allowed = allowedRoles.length == 0
                ? EnumSet.noneOf(UserRole.class)
                : EnumSet.copyOf(Arrays.asList(allowedRoles));
        if (!allowed.contains(user.getRole())) {
            throw deny("User '" + user.getUsername() + "' (" + user.getRole()
                    + ") is not allowed to do this. Allowed roles: " + allowed);
        }
        return user;
    }

    public boolean hasRole(UserRole role) {
        return currentAppUser().map(user -> user.hasRole(role)).orElse(false);
    }

    /** The Mechanic linked to the current user. The user must have role MECHANIC and a linked mechanic. */
    public Mechanic requireCurrentMechanic() {
        AppUser user = requireAnyRole(UserRole.MECHANIC);
        Mechanic mechanic = mechanicRepository.findByUser_Username(user.getUsername())
                .orElseThrow(() -> deny("User '" + user.getUsername() + "' is not linked to a mechanic"));
        if (!mechanic.isActive()) {
            throw deny("Mechanic " + mechanic.getCode() + " is not active");
        }
        return mechanic;
    }

    /**
     * Step B4: the current user must be a mechanic whose specialty matches the job.
     * Returns that mechanic so the caller can, for example, log hours in their name.
     */
    public Mechanic requireCanWorkOn(RepairJob job) {
        Mechanic mechanic = requireCurrentMechanic();
        if (!canWorkOn(mechanic, job)) {
            throw deny("Mechanic " + mechanic.getCode() + " (" + mechanic.getSpecialty()
                    + ") cannot edit a " + job.getRequiredSpecialty() + " job");
        }
        return mechanic;
    }

    /**
     * Who may change a job (details, complete, re-open, add it to an order):
     * the roles in {@code alsoAllowed} (e.g. RECEPTIONIST, ADMIN), or a MECHANIC of the job's specialty.
     * Every other user gets a 403.
     */
    public AppUser requireCanEditJob(RepairJob job, UserRole... alsoAllowed) {
        AppUser user = requireCurrentUser();
        if (Arrays.asList(alsoAllowed).contains(user.getRole())) {
            return user;
        }
        if (user.hasRole(UserRole.MECHANIC)) {
            requireCanWorkOn(job);
            return user;
        }
        throw deny("User '" + user.getUsername() + "' (" + user.getRole() + ") cannot edit "
                + job.getRequiredSpecialty() + " jobs");
    }

    /** Pure rule, also used by services that already have the mechanic. */
    public static boolean canWorkOn(Mechanic mechanic, RepairJob job) {
        return mechanic != null && job != null && mechanic.hasSpecialty(job.getRequiredSpecialty());
    }

    private Optional<AppUser> currentAppUser() {
        if (userContext.isSystem()) {
            return Optional.empty();
        }
        return appUserRepository.findByUsername(userContext.currentUsername()).filter(AppUser::isActive);
    }

    private UnauthorizedActionException deny(String message) {
        log.warn("Access denied for '{}': {}", userContext.currentUsername(), message);
        return new UnauthorizedActionException(message);
    }
}

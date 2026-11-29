package com.carworkshop.testdata;

import com.carworkshop.model.AppUser;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.security.UserContext;

import java.util.Optional;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * A REAL {@link AccessPolicy} on top of mocked user lookups, so service tests check the real
 * permission rules (the same idea as RepairOrderServiceTest).
 *
 * <pre>
 * TestAccess access = new TestAccess();
 * service = new SomeService(..., access.policy(), ...);
 * access.actAs("finance1", UserRole.FINANCE);
 * </pre>
 */
public final class TestAccess {

    private final UserContext userContext = mock(UserContext.class);
    private final AppUserRepository users = mock(AppUserRepository.class);
    private final MechanicRepository mechanics = mock(MechanicRepository.class);
    private final AccessPolicy policy = new AccessPolicy(userContext, users, mechanics);

    public AccessPolicy policy() {
        return policy;
    }

    /** The next calls are made by this user (created on the fly with that role). */
    public AppUser actAs(String username, UserRole role) {
        AppUser user = TestData.user(username, role);
        when(users.findByUsername(username)).thenReturn(Optional.of(user));
        when(userContext.currentUsername()).thenReturn(username);
        return user;
    }

    /** The next calls are made by this mechanic, logged in as {@code username}. */
    public Mechanic actAsMechanic(String username, Mechanic mechanic) {
        AppUser user = actAs(username, UserRole.MECHANIC);
        mechanic.linkUser(user);
        when(mechanics.findByUser_Username(username)).thenReturn(Optional.of(mechanic));
        return mechanic;
    }
}

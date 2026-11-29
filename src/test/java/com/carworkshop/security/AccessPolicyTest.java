package com.carworkshop.security;

import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AccessPolicyTest {

    @Mock
    UserContext userContext;

    @Mock
    AppUserRepository appUserRepository;

    @Mock
    MechanicRepository mechanicRepository;

    @InjectMocks
    AccessPolicy accessPolicy;

    private void loggedInAs(AppUser user) {
        when(userContext.currentUsername()).thenReturn(user.getUsername());
        when(appUserRepository.findByUsername(user.getUsername())).thenReturn(Optional.of(user));
    }

    private Mechanic linkedMechanic(AppUser user, Specialty specialty) {
        Mechanic mechanic = TestData.mechanic(specialty);
        mechanic.linkUser(user);
        when(mechanicRepository.findByUser_Username(user.getUsername())).thenReturn(Optional.of(mechanic));
        return mechanic;
    }

    private EngineJob engineJob() {
        RepairOrder order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        return TestData.addJob(order, TestData.engineJob(), 10L);
    }

    @Test
    void requestWithoutUserIsDenied() {
        when(userContext.currentUsername()).thenReturn(UserContext.SYSTEM_USER);
        when(userContext.isSystem()).thenReturn(true);

        assertThatThrownBy(() -> accessPolicy.requireCurrentUser())
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("X-User-Id");
    }

    @Test
    void unknownUserIsDenied() {
        when(userContext.currentUsername()).thenReturn("ghost");
        when(appUserRepository.findByUsername("ghost")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accessPolicy.requireCurrentUser())
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("Unknown user 'ghost'");
    }

    @Test
    void deactivatedUserIsDenied() {
        AppUser user = TestData.user("reception1", UserRole.RECEPTIONIST);
        user.deactivate();
        loggedInAs(user);

        assertThatThrownBy(() -> accessPolicy.requireCurrentUser())
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("deactivated");
    }

    @Test
    void allowedRolePassesAndOtherRolesAreDenied() {
        AppUser reception = TestData.user("reception1", UserRole.RECEPTIONIST);
        loggedInAs(reception);

        assertThat(accessPolicy.requireAnyRole(UserRole.RECEPTIONIST, UserRole.ADMIN)).isSameAs(reception);
        assertThatThrownBy(() -> accessPolicy.requireAnyRole(UserRole.FINANCE))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("RECEPTIONIST");
    }

    @Test
    void adminIsNotAllowedAutomatically() {
        loggedInAs(TestData.user("admin1", UserRole.ADMIN));

        assertThatThrownBy(() -> accessPolicy.requireAnyRole(UserRole.MECHANIC))
                .isInstanceOf(UnauthorizedActionException.class);
    }

    @Test
    void mechanicCanWorkOnAJobOfTheirOwnSpecialty() {
        AppUser user = TestData.user("mechanic1", UserRole.MECHANIC);
        loggedInAs(user);
        Mechanic mechanic = linkedMechanic(user, Specialty.ENGINE);

        assertThat(accessPolicy.requireCanWorkOn(engineJob())).isSameAs(mechanic);
    }

    @Test
    void mechanicCannotWorkOnAJobOfAnotherSpecialty() {
        AppUser user = TestData.user("bodywork1", UserRole.MECHANIC);
        loggedInAs(user);
        linkedMechanic(user, Specialty.BODYWORK);

        assertThatThrownBy(() -> accessPolicy.requireCanWorkOn(engineJob()))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("BODYWORK")
                .hasMessageContaining("ENGINE job");
    }

    @Test
    void mechanicUserWithoutLinkedMechanicIsDenied() {
        AppUser user = TestData.user("mechanic9", UserRole.MECHANIC);
        loggedInAs(user);
        when(mechanicRepository.findByUser_Username("mechanic9")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> accessPolicy.requireCurrentMechanic())
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("not linked");
    }
}

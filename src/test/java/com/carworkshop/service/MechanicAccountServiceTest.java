package com.carworkshop.service;

import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.exception.UserNotFoundException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MechanicAccountServiceTest {

    @Mock MechanicService mechanicService;
    @Mock MechanicRepository mechanicRepository;
    @Mock AppUserRepository appUserRepository;
    @Mock AccessPolicy accessPolicy;
    @Mock AuditService auditService;

    private MechanicAccountService service;
    private Mechanic mechanic;

    @BeforeEach
    void setUp() {
        service = new MechanicAccountService(mechanicService, mechanicRepository, appUserRepository,
                accessPolicy, auditService);
        mechanic = TestData.mechanic(Specialty.ENGINE);
        when(mechanicService.getMechanic("MEC-001")).thenReturn(mechanic);
        when(accessPolicy.requireAnyRole(UserRole.ADMIN)).thenReturn(TestData.user("admin1", UserRole.ADMIN));
    }

    private void userExists(String username, UserRole role) {
        when(appUserRepository.findByUsername(username)).thenReturn(Optional.of(TestData.user(username, role)));
    }

    @Test
    void adminLinksAMechanicToTheirUser() {
        userExists("engine1", UserRole.MECHANIC);

        service.linkUser("MEC-001", " Engine1 ");

        assertThat(mechanic.getUser().getUsername()).isEqualTo("engine1");
        verify(auditService).recordFieldChange("Mechanic", "MEC-001", "user", null, "engine1", "admin1");
    }

    @Test
    void onlyAdminCanLinkUsers() {
        when(accessPolicy.requireAnyRole(UserRole.ADMIN)).thenThrow(new UnauthorizedActionException("no"));

        assertThatThrownBy(() -> service.linkUser("MEC-001", "engine1"))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(mechanic.getUser()).isNull();
    }

    @Test
    void userMustExistAndHaveRoleMechanic() {
        when(appUserRepository.findByUsername("ghost")).thenReturn(Optional.empty());
        userExists("reception1", UserRole.RECEPTIONIST);

        assertThatThrownBy(() -> service.linkUser("MEC-001", "ghost"))
                .isInstanceOf(UserNotFoundException.class);
        assertThatThrownBy(() -> service.linkUser("MEC-001", "reception1"))
                .isInstanceOf(InvalidRequestException.class);
    }

    @Test
    void aUserCanBelongToOnlyOneMechanic() {
        userExists("engine1", UserRole.MECHANIC);
        Mechanic other = TestData.mechanic(2L, Specialty.ENGINE);
        when(mechanicRepository.findByUser_Username("engine1")).thenReturn(Optional.of(other));

        assertThatThrownBy(() -> service.linkUser("MEC-001", "engine1"))
                .isInstanceOf(DuplicateResourceException.class);
    }
}

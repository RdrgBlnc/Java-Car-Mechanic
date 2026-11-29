package com.carworkshop.service;

import com.carworkshop.dto.request.MechanicRequest;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.MechanicNotFoundException;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class MechanicServiceTest {

    @Mock
    MechanicRepository mechanicRepository;

    @Mock
    AuditService auditService;

    MechanicService mechanicService;

    @BeforeEach
    void setUp() {
        mechanicService = new MechanicService(mechanicRepository, auditService);
    }

    @Test
    void registerMechanic_assignsCodeAndRoundsRateToTwoDecimals() {
        when(mechanicRepository.save(any(Mechanic.class))).thenAnswer(TestData.saveWithId(2L));
        MechanicRequest request = new MechanicRequest("Sarah", "Wilson", Specialty.BODYWORK, new BigDecimal("40"));

        Mechanic result = mechanicService.registerMechanic(request, "admin");

        assertEquals("MEC-002", result.getCode());
        assertEquals(new BigDecimal("40.00"), result.getHourlyRate());
        verify(auditService).recordCreation("Mechanic", "MEC-002", "admin");
    }

    @Test
    void registerMechanic_rejectsZeroHourlyRate() {
        MechanicRequest request = new MechanicRequest("Sarah", "Wilson", Specialty.BODYWORK, BigDecimal.ZERO);

        assertThrows(InvalidRequestException.class, () -> mechanicService.registerMechanic(request, "admin"));
        verifyNoInteractions(mechanicRepository);
    }

    @Test
    void changeHourlyRate_recordsOldAndNewRateInAudit() {
        Mechanic mechanic = TestData.mechanic(Specialty.ENGINE);
        when(mechanicRepository.findByCode("MEC-001")).thenReturn(Optional.of(mechanic));

        mechanicService.changeHourlyRate("MEC-001", new BigDecimal("50.00"), "finance1");

        assertEquals(new BigDecimal("50.00"), mechanic.getHourlyRate());
        verify(auditService).recordFieldChange("Mechanic", "MEC-001", "hourlyRate",
                new BigDecimal("45.00"), new BigDecimal("50.00"), "finance1");
    }

    @Test
    void getMechanic_throwsNotFoundForUnknownCode() {
        when(mechanicRepository.findByCode("MEC-999")).thenReturn(Optional.empty());

        assertThrows(MechanicNotFoundException.class, () -> mechanicService.getMechanic("MEC-999"));
    }
}

package com.carworkshop.service;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.AuditEntry;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.repository.AuditEntryRepository;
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
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class AuditServiceTest {

    @Mock
    AuditEntryRepository auditEntryRepository;

    AuditService auditService;

    @BeforeEach
    void setUp() {
        auditService = new AuditService(auditEntryRepository, TestData.fixedClock());
    }

    private void givenSaveReturnsTheEntry() {
        when(auditEntryRepository.save(any(AuditEntry.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void recordFieldChange_storesOldAndNewValuesWithUserAndTime() {
        givenSaveReturnsTheEntry();

        AuditEntry entry = auditService.recordFieldChange("Quote", "QUO-0001", "amount",
                new BigDecimal("200.00"), new BigDecimal("180.00"), "finance1").orElseThrow();

        assertEquals(AuditAction.UPDATED, entry.getAction());
        assertEquals("200.00", entry.getOldValue());
        assertEquals("180.00", entry.getNewValue());
        assertEquals("finance1", entry.getPerformedBy());
        assertEquals(TestData.NOW, entry.getPerformedAt());
    }

    @Test
    void recordFieldChange_ignoresSameAmountWrittenWithDifferentScale() {
        Optional<AuditEntry> result = auditService.recordFieldChange("Mechanic", "MEC-001", "hourlyRate",
                new BigDecimal("45"), new BigDecimal("45.00"), "finance1");

        assertTrue(result.isEmpty());
        verifyNoInteractions(auditEntryRepository);
    }

    @Test
    void recordCreation_usesSystemUserWhenNoUserIsGiven() {
        givenSaveReturnsTheEntry();

        AuditEntry entry = auditService.recordCreation("Customer", "CUS-0001", "   ");

        assertEquals(AuditService.SYSTEM_USER, entry.getPerformedBy());
        assertEquals(AuditAction.CREATED, entry.getAction());
    }

    @Test
    void getEntriesBetween_rejectsFromDateAfterToDate() {
        assertThrows(InvalidRequestException.class,
                () -> auditService.getEntriesBetween(TestData.NOW, TestData.NOW.minusDays(1)));
        verifyNoInteractions(auditEntryRepository);
    }
}

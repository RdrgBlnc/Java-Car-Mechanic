package com.carworkshop.service;

import com.carworkshop.dto.request.SparePartRequest;
import com.carworkshop.dto.request.SparePartUpdateRequest;
import com.carworkshop.exception.DuplicateResourceException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.SparePartRepository;
import com.carworkshop.testdata.TestAccess;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SparePartServiceTest {

    @Mock SparePartRepository sparePartRepository;
    @Mock AuditService auditService;

    private final TestAccess access = new TestAccess();
    private SparePartService service;

    @BeforeEach
    void setUp() {
        service = new SparePartService(sparePartRepository, auditService, access.policy());
    }

    @Test
    void partsManagerAddsAPartWithANormalisedPartNumber() {
        access.actAs("parts1", UserRole.PARTS_MANAGER);
        when(sparePartRepository.existsByPartNumber("BP-100")).thenReturn(false);
        when(sparePartRepository.save(any(SparePart.class))).thenAnswer(TestData.saveWithId(4L));

        SparePart part = service.createPart(new SparePartRequest("bp-100", "Brake pads", new BigDecimal("12.5"), 10, 2));

        assertThat(part.getCode()).isEqualTo("PRT-0004");
        assertThat(part.getPartNumber()).isEqualTo("BP-100");
        assertThat(part.getUnitPrice()).isEqualTo(new BigDecimal("12.50"));
        verify(auditService).recordCreation("SparePart", "PRT-0004", "parts1");
    }

    @Test
    void duplicatePartNumberIsRejected() {
        access.actAs("parts1", UserRole.PARTS_MANAGER);
        when(sparePartRepository.existsByPartNumber("BP-100")).thenReturn(true);

        assertThatThrownBy(() -> service.createPart(
                new SparePartRequest("BP-100", "Brake pads", new BigDecimal("12.50"), 10, 2)))
                .isInstanceOf(DuplicateResourceException.class);
        verify(sparePartRepository, never()).save(any());
    }

    @Test
    void mechanicCannotChangeTheStock() {
        access.actAs("engine1", UserRole.MECHANIC);

        assertThatThrownBy(() -> service.addStock("PRT-0001", 5))
                .isInstanceOf(UnauthorizedActionException.class);
        verifyNoInteractions(sparePartRepository, auditService);
    }

    @Test
    void priceChangeIsAuditedButUnchangedFieldsAreNot() {
        access.actAs("parts1", UserRole.PARTS_MANAGER);
        SparePart pads = TestData.sparePart(); // "Brake pads (front)", 12.50, reorder level 2
        when(sparePartRepository.findByCode("PRT-0001")).thenReturn(Optional.of(pads));

        service.updatePart("PRT-0001", new SparePartUpdateRequest("Brake pads (front)", new BigDecimal("14.00"), 2));

        assertThat(pads.getUnitPrice()).isEqualByComparingTo("14.00");
        verify(auditService).recordFieldChange("SparePart", "PRT-0001", "unitPrice",
                new BigDecimal("12.50"), new BigDecimal("14.00"), "parts1");
        verify(auditService, never()).recordFieldChange(any(), any(), org.mockito.ArgumentMatchers.eq("name"),
                any(), any(), any());
    }
}

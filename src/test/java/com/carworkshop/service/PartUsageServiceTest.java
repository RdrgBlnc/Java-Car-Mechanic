package com.carworkshop.service;

import com.carworkshop.dto.request.PartUsageRequest;
import com.carworkshop.exception.InsufficientStockException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.SparePart;
import com.carworkshop.model.enums.PartUsageStatus;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.PartUsageRepository;
import com.carworkshop.service.event.RepairJobRemoving;
import com.carworkshop.service.event.RepairOrderStatusChanged;
import com.carworkshop.testdata.TestAccess;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** F5/F6: what adding a part does to the stock, depending on the order's status, and the event reactions. */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PartUsageServiceTest {

    @Mock PartUsageRepository partUsageRepository;
    @Mock SparePartService sparePartService;
    @Mock RepairOrderService repairOrderService;
    @Mock CostService costService;
    @Mock RecordLockService lockService;
    @Mock AuditService auditService;

    private final TestAccess access = new TestAccess();
    private PartUsageService service;
    private RepairOrder order;
    private EngineJob engine;
    private Mechanic engineMechanic;
    private SparePart pads; // 10 in stock, 12.50

    @BeforeEach
    void setUp() {
        service = new PartUsageService(partUsageRepository, sparePartService, repairOrderService, costService,
                access.policy(), lockService, auditService, TestData.fixedClock());
        order = TestData.repairOrder(TestData.vehicle(TestData.customer()));
        engine = TestData.addJob(order, TestData.engineJob(), 10L);
        engineMechanic = TestData.mechanic(1L, Specialty.ENGINE);
        engine.assignMechanic(engineMechanic);
        pads = TestData.sparePart();

        when(repairOrderService.getJob("RO-1001", 10L)).thenReturn(engine);
        when(sparePartService.getActivePart("PRT-0001")).thenReturn(pads);
        when(partUsageRepository.save(any())).thenAnswer(TestData.saveWithId(1L));
        when(costService.overQuoteWarning(any())).thenReturn(Optional.empty());
    }

    private PartUsageService.PartLineResult add(int quantity) {
        return service.addPart("RO-1001", 10L, new PartUsageRequest("PRT-0001", quantity));
    }

    @Test
    void partAddedToAnOpenOrderIsOnlyPlanned() {
        access.actAs("reception1", UserRole.RECEPTIONIST);

        PartUsage usage = add(2).usage();

        assertThat(usage.getStatus()).isEqualTo(PartUsageStatus.PLANNED);
        assertThat(pads.getAvailableQuantity()).isEqualTo(10);
    }

    @Test
    void partAddedWhileWorkingIsTakenFromStockAndReportsTheOverQuoteWarning() {
        TestData.startWork(order);
        access.actAsMechanic("engine1", engineMechanic);
        when(costService.overQuoteWarning(order)).thenReturn(Optional.of("above the approved quote"));

        PartUsageService.PartLineResult result = add(3);

        assertThat(result.usage().getStatus()).isEqualTo(PartUsageStatus.CONSUMED);
        assertThat(pads.getStockQuantity()).isEqualTo(7);
        assertThat(result.costWarning()).contains("above the approved quote");
    }

    @Test
    void bodyworkTechCannotPutPartsOnAnEngineJob() {
        TestData.startWork(order);
        access.actAsMechanic("body1", TestData.mechanic(2L, Specialty.BODYWORK));

        assertThatThrownBy(() -> add(1)).isInstanceOf(UnauthorizedActionException.class);
        verify(partUsageRepository, never()).save(any());
        assertThat(pads.getStockQuantity()).isEqualTo(10);
    }

    @Test
    void usingMorePartsThanInStockIsRejected() {
        TestData.startWork(order);
        access.actAs("parts1", UserRole.PARTS_MANAGER);

        assertThatThrownBy(() -> add(11)).isInstanceOf(InsufficientStockException.class);
        verify(partUsageRepository, never()).save(any());
    }

    @Test
    void approvingTheOrderReservesItsPlannedParts() {
        PartUsage planned = TestData.partUsage(1L, engine, pads, 4);
        when(partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(1L)).thenReturn(List.of(planned));

        service.onOrderStatusChanged(new RepairOrderStatusChanged(order, RepairOrderStatus.QUOTED,
                RepairOrderStatus.APPROVED, "reception1"));

        assertThat(planned.getStatus()).isEqualTo(PartUsageStatus.RESERVED);
        assertThat(pads.getReservedQuantity()).isEqualTo(4);
    }

    @Test
    void approvalFailsWhenAPlannedPartIsNotInStock() {
        PartUsage planned = TestData.partUsage(1L, engine, pads, 11);
        when(partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(1L)).thenReturn(List.of(planned));

        assertThatThrownBy(() -> service.onOrderStatusChanged(new RepairOrderStatusChanged(order,
                RepairOrderStatus.QUOTED, RepairOrderStatus.APPROVED, "reception1")))
                .isInstanceOf(InsufficientStockException.class);
    }

    @Test
    void cancellingTheOrderGivesReservedPartsBack() {
        PartUsage reserved = TestData.partUsage(1L, engine, pads, 4);
        reserved.reserve(NOW);
        when(partUsageRepository.findByJob_RepairOrder_IdOrderByIdAsc(1L)).thenReturn(List.of(reserved));

        service.onOrderStatusChanged(new RepairOrderStatusChanged(order, RepairOrderStatus.APPROVED,
                RepairOrderStatus.CANCELLED, "reception1"));

        assertThat(reserved.getStatus()).isEqualTo(PartUsageStatus.RELEASED);
        assertThat(pads.getAvailableQuantity()).isEqualTo(10);
    }

    @Test
    void jobWithUsedPartsCannotBeRemoved() {
        PartUsage used = TestData.partUsage(1L, engine, pads, 1);
        used.consume(NOW);
        when(partUsageRepository.findByJob_IdOrderByIdAsc(10L)).thenReturn(List.of(used));

        assertThatThrownBy(() -> service.onJobRemoving(new RepairJobRemoving(engine, "reception1")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("spare parts used on it");
        verify(partUsageRepository, never()).deleteAll(anyList());
    }
}

package com.carworkshop.service;

import com.carworkshop.dto.request.RepairJobRequest;
import com.carworkshop.dto.request.RepairJobUpdateRequest;
import com.carworkshop.dto.request.RepairOrderRequest;
import com.carworkshop.dto.request.WorkLogRequest;
import com.carworkshop.exception.ActiveRepairOrderExistsException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.RecordLockedException;
import com.carworkshop.exception.RepairJobNotFoundException;
import com.carworkshop.exception.RepairOrderNotFoundException;
import com.carworkshop.exception.UnauthorizedActionException;
import com.carworkshop.model.AppUser;
import com.carworkshop.model.Appointment;
import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.ElectricalJob;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.WorkLog;
import com.carworkshop.model.enums.AuditAction;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.model.enums.UserRole;
import com.carworkshop.repository.AppUserRepository;
import com.carworkshop.repository.MechanicRepository;
import com.carworkshop.repository.RepairJobRepository;
import com.carworkshop.repository.RepairOrderRepository;
import com.carworkshop.repository.WorkLogRepository;
import com.carworkshop.security.AccessPolicy;
import com.carworkshop.security.UserContext;
import com.carworkshop.service.event.RepairOrderStatusChanged;
import com.carworkshop.service.notification.NotificationService;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;
import java.util.Optional;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * F2 repair orders + B4 role rules. Uses a real AccessPolicy (only the user lookup is mocked),
 * so the allowed / forbidden cases test the real permission rules.
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class RepairOrderServiceTest {

    @Mock RepairOrderRepository repairOrderRepository;
    @Mock RepairJobRepository repairJobRepository;
    @Mock WorkLogRepository workLogRepository;
    @Mock VehicleService vehicleService;
    @Mock MechanicService mechanicService;
    @Mock AppointmentService appointmentService;
    @Mock AuditService auditService;
    @Mock UserContext userContext;
    @Mock AppUserRepository appUserRepository;
    @Mock MechanicRepository mechanicRepository;
    @Mock RecordLockService lockService;
    @Mock NotificationService notificationService;
    @Mock ApplicationEventPublisher eventPublisher;

    private RepairOrderService service;
    private Vehicle vehicle;
    private RepairOrder order;
    private Mechanic engineMechanic;
    private Mechanic bodyworkTech;

    @BeforeEach
    void setUp() {
        AccessPolicy accessPolicy = new AccessPolicy(userContext, appUserRepository, mechanicRepository);
        service = new RepairOrderService(repairOrderRepository, repairJobRepository, workLogRepository,
                vehicleService, mechanicService, appointmentService, auditService, accessPolicy,
                lockService, notificationService, eventPublisher, TestData.fixedClock());

        vehicle = TestData.vehicle(TestData.customer());
        order = TestData.repairOrder(vehicle);
        engineMechanic = TestData.mechanic(1L, Specialty.ENGINE);
        bodyworkTech = TestData.mechanic(2L, Specialty.BODYWORK);
        linkUser(engineMechanic, "engine1");
        linkUser(bodyworkTech, "body1");
        addUser("reception1", UserRole.RECEPTIONIST);
        addUser("finance1", UserRole.FINANCE);

        when(vehicleService.getVehicle("VEH-0001")).thenReturn(vehicle);
        when(repairOrderRepository.findByCode("RO-1001")).thenReturn(Optional.of(order));
        when(mechanicService.getMechanic("MEC-001")).thenReturn(engineMechanic);
        when(mechanicService.getMechanic("MEC-002")).thenReturn(bodyworkTech);
        when(repairJobRepository.save(any())).thenAnswer(TestData.saveWithId(10L));
        when(workLogRepository.save(any())).thenAnswer(TestData.saveWithId(50L));
    }

    private AppUser addUser(String username, UserRole role) {
        AppUser user = TestData.user(username, role);
        when(appUserRepository.findByUsername(username)).thenReturn(Optional.of(user));
        return user;
    }

    private void linkUser(Mechanic mechanic, String username) {
        mechanic.linkUser(addUser(username, UserRole.MECHANIC));
        when(mechanicRepository.findByUser_Username(username)).thenReturn(Optional.of(mechanic));
    }

    private void actAs(String username) {
        when(userContext.currentUsername()).thenReturn(username);
    }

    /** RO-1001 with an engine job (id 10, MEC-001) and a bodywork job (id 11, MEC-002), IN_PROGRESS. */
    private void orderInProgress() {
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        BodyworkJob bodywork = TestData.addJob(order, TestData.bodyworkJob(), 11L);
        engine.assignMechanic(engineMechanic);
        bodywork.assignMechanic(bodyworkTech);
        TestData.startWork(order);
        when(repairJobRepository.findByIdAndRepairOrder_Code(10L, "RO-1001")).thenReturn(Optional.of(engine));
        when(repairJobRepository.findByIdAndRepairOrder_Code(11L, "RO-1001")).thenReturn(Optional.of(bodywork));
    }

    private static RepairJobRequest jobRequest(Specialty type) {
        return new RepairJobRequest(type, "Some work", new BigDecimal("1.5"), "Brakes", "Bumper", true,
                "Lights", "p0562");
    }

    // ---------- Opening orders ----------

    @Test
    void receptionistOpensAnOrderForAVehicle() {
        actAs("reception1");
        when(repairOrderRepository.save(any())).thenAnswer(TestData.saveWithId(1L));

        RepairOrder opened = service.openOrder(new RepairOrderRequest("VEH-0001", "Strange noise", null));

        assertThat(opened.getCode()).isEqualTo("RO-1001");
        assertThat(opened.getStatus()).isEqualTo(RepairOrderStatus.OPEN);
        assertThat(opened.getOpenedBy()).isEqualTo("reception1");
        assertThat(opened.getOpenedAt()).isEqualTo(NOW);
        verify(auditService).recordCreation("RepairOrder", "RO-1001", "reception1");
    }

    @Test
    void secondActiveOrderForTheSameVehicleIsRejected() {
        actAs("reception1");
        when(repairOrderRepository.findFirstByVehicle_IdAndStatusIn(eq(vehicle.getId()), any()))
                .thenReturn(Optional.of(order));

        assertThatThrownBy(() -> service.openOrder(new RepairOrderRequest("VEH-0001", "Another problem", null)))
                .isInstanceOf(ActiveRepairOrderExistsException.class)
                .hasMessageContaining("RO-1001");
        verify(repairOrderRepository, never()).save(any());
    }

    @Test
    void mechanicCannotOpenAnOrder() {
        actAs("engine1");

        assertThatThrownBy(() -> service.openOrder(new RepairOrderRequest("VEH-0001", "Noise", null)))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(repairOrderRepository, never()).save(any());
    }

    // ---------- Jobs ----------

    @Test
    void addJobCreatesTheSubclassMatchingTheType() {
        actAs("reception1");

        RepairJob job = service.addJob("RO-1001", jobRequest(Specialty.ELECTRICAL));

        assertThat(job).isInstanceOf(ElectricalJob.class);
        assertThat(((ElectricalJob) job).getFaultCode()).isEqualTo("P0562");
        assertThat(order.getJobs()).containsExactly(job);
        verify(auditService).record(eq("RepairOrder"), eq("RO-1001"), eq(AuditAction.UPDATED), eq("jobs"),
                any(), anyString(), eq("reception1"));
    }

    @Test
    void mechanicCanAddAJobOfTheirOwnSpecialtyOnly() {
        actAs("body1");

        assertThat(service.addJob("RO-1001", jobRequest(Specialty.BODYWORK))).isInstanceOf(BodyworkJob.class);
        assertThatThrownBy(() -> service.addJob("RO-1001", jobRequest(Specialty.ENGINE)))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(order.getJobs()).hasSize(1);
    }

    @Test
    void assigningAMechanicOfTheWrongSpecialtyIsRejected() {
        actAs("reception1");
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        when(repairJobRepository.findByIdAndRepairOrder_Code(10L, "RO-1001")).thenReturn(Optional.of(engine));

        service.assignMechanic("RO-1001", 10L, "MEC-001");
        assertThatThrownBy(() -> service.assignMechanic("RO-1001", 10L, "MEC-002"))
                .isInstanceOf(InvalidRequestException.class);

        assertThat(engine.getMechanics()).containsExactly(engineMechanic);
    }

    @Test
    void jobOfAnotherOrderIsNotFound() {
        actAs("reception1");
        when(repairJobRepository.findByIdAndRepairOrder_Code(anyLong(), eq("RO-1001"))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getJob("RO-1001", 99L))
                .isInstanceOf(RepairJobNotFoundException.class);
    }

    // ---------- Hours (B4: own specialty only) ----------

    @Test
    void mechanicLogsHoursOnAJobOfTheirSpecialty() {
        orderInProgress();
        actAs("engine1");

        WorkLog log = service.logHours("RO-1001", 10L, new WorkLogRequest(new BigDecimal("2.5"), null, "Pads"));

        assertThat(log.getMechanic()).isSameAs(engineMechanic);
        assertThat(log.getHours()).isEqualByComparingTo("2.50");
        assertThat(log.getWorkDate()).isEqualTo(NOW.toLocalDate());
        assertThat(log.getLoggedBy()).isEqualTo("engine1");
        assertThat(order.getTotalHours()).isEqualByComparingTo("2.50");
    }

    @Test
    void bodyworkTechCannotLogHoursOnAnEngineJob() {
        orderInProgress();
        actAs("body1");

        assertThatThrownBy(() -> service.logHours("RO-1001", 10L,
                new WorkLogRequest(BigDecimal.ONE, null, null)))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("cannot edit a ENGINE job");
        assertThat(order.getTotalHours()).isEqualByComparingTo("0");
    }

    @Test
    void nonMechanicCannotLogHours() {
        orderInProgress();
        actAs("reception1");

        assertThatThrownBy(() -> service.logHours("RO-1001", 10L,
                new WorkLogRequest(BigDecimal.ONE, null, null)))
                .isInstanceOf(UnauthorizedActionException.class);
    }

    @Test
    void bodyworkTechCannotCompleteAnEngineJob() {
        orderInProgress();
        TestData.logHours(order.getJobs().get(0), engineMechanic, "1");
        actAs("body1");

        assertThatThrownBy(() -> service.completeJob("RO-1001", 10L))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(order.getJobs().get(0).isCompleted()).isFalse();
    }

    // ---------- Status ----------

    @Test
    void orderGoesThroughItsLifeCycleAndEachChangeIsAudited() {
        actAs("reception1");

        service.changeStatus("RO-1001", RepairOrderStatus.QUOTED);
        service.changeStatus("RO-1001", RepairOrderStatus.APPROVED);

        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.APPROVED);
        verify(auditService).recordStatusChange("RepairOrder", "RO-1001",
                RepairOrderStatus.QUOTED, RepairOrderStatus.APPROVED, "reception1");
    }

    @Test
    void invoicedStatusCannotBeSetFromTheStatusEndpoint() {
        actAs("finance1");

        assertThatThrownBy(() -> service.changeStatus("RO-1001", RepairOrderStatus.INVOICED))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("invoicing");
    }

    @Test
    void onlyAnAssignedMechanicCanCompleteTheOrder() {
        orderInProgress();
        Mechanic outsider = TestData.mechanic(3L, Specialty.ENGINE);
        linkUser(outsider, "engine2");
        for (RepairJob job : order.getJobs()) {
            TestData.logHours(job, job.getMechanics().get(0), "1");
            job.markCompleted();
        }

        actAs("engine2");
        assertThatThrownBy(() -> service.changeStatus("RO-1001", RepairOrderStatus.COMPLETED))
                .isInstanceOf(UnauthorizedActionException.class)
                .hasMessageContaining("not assigned");

        actAs("engine1");
        service.changeStatus("RO-1001", RepairOrderStatus.COMPLETED);
        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.COMPLETED);
        assertThat(order.getCompletedAt()).isEqualTo(NOW);
        verify(notificationService).notifyCarReady(order); // F4: "car ready" notice
    }

    @Test
    void otherStatusChangesSendNoCarReadyNotice() {
        actAs("reception1");

        service.changeStatus("RO-1001", RepairOrderStatus.QUOTED);

        verify(notificationService, never()).notifyCarReady(any());
    }

    @Test
    void financeCannotMoveAnOrderToInProgress() {
        actAs("finance1");

        assertThatThrownBy(() -> service.changeStatus("RO-1001", RepairOrderStatus.QUOTED))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.OPEN);
    }

    // ---------- Locking (F8) ----------

    @Test
    void editingTheOrderTakesTheOrderLockForTheCurrentUser() {
        actAs("reception1");

        service.changeStatus("RO-1001", RepairOrderStatus.QUOTED);

        verify(lockService).acquireFor("RepairOrder", "RO-1001", "reception1");
    }

    @Test
    void orderLockedByAnotherUserIsReadOnly() {
        actAs("reception1");
        when(lockService.acquireFor("RepairOrder", "RO-1001", "reception1"))
                .thenThrow(new RecordLockedException("RO-1001", "reception2", NOW.plusMinutes(15)));

        assertThatThrownBy(() -> service.changeStatus("RO-1001", RepairOrderStatus.QUOTED))
                .isInstanceOf(RecordLockedException.class)
                .hasMessageContaining("reception2");
        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.OPEN);
        verify(auditService, never()).recordStatusChange(any(), any(), any(), any(), any());
    }

    @Test
    void completingAJobLocksTheJobNotTheOrder() {
        orderInProgress();
        TestData.logHours(order.getJobs().get(0), engineMechanic, "1");
        actAs("engine1");

        service.completeJob("RO-1001", 10L);

        verify(lockService).acquireFor("RepairJob", "RO-1001/JOB-10", "engine1");
        verify(lockService, never()).acquireFor(eq("RepairOrder"), any(), any());
    }

    @Test
    void loggingHoursOnlyChecksTheJobLockWithoutTakingIt() {
        orderInProgress();
        actAs("engine1");

        service.logHours("RO-1001", 10L, new WorkLogRequest(BigDecimal.ONE, null, null));

        verify(lockService).requireNotLockedByOthers("RepairJob", "RO-1001/JOB-10", "engine1");
        verify(lockService, never()).acquireFor(any(), any(), any());
    }

    @Test
    void unauthorizedUserNeverTakesALock() {
        actAs("finance1");

        assertThatThrownBy(() -> service.changeStatus("RO-1001", RepairOrderStatus.QUOTED))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(lockService, never()).acquireFor(any(), any(), any());
    }

    // ---------- B7: remaining F2 operations ----------

    @Test
    void orderCanBeLinkedToTheAppointmentOfTheSameVehicle() {
        actAs("reception1");
        when(repairOrderRepository.save(any())).thenAnswer(TestData.saveWithId(1L));
        Appointment appointment = TestData.appointment(1L, vehicle.getCustomer(), vehicle, engineMechanic,
                NOW.plusHours(1), 60);
        when(appointmentService.getAppointment("APT-1001")).thenReturn(appointment);

        RepairOrder opened = service.openOrder(new RepairOrderRequest("VEH-0001", "Noise", "APT-1001"));

        assertThat(opened.getAppointment()).isSameAs(appointment);
    }

    @Test
    void appointmentOfAnotherVehicleCannotBeLinked() {
        actAs("reception1");
        Vehicle otherCar = TestData.vehicle(2L, vehicle.getCustomer(), "5678DEF");
        Appointment appointment = TestData.appointment(1L, vehicle.getCustomer(), otherCar, engineMechanic,
                NOW.plusHours(1), 60);
        when(appointmentService.getAppointment("APT-1001")).thenReturn(appointment);

        assertThatThrownBy(() -> service.openOrder(new RepairOrderRequest("VEH-0001", "Noise", "APT-1001")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("different vehicle");
        verify(repairOrderRepository, never()).save(any());
    }

    @Test
    void searchUsesTheFirstFilterGivenAndDefaultsToActiveOrders() {
        service.findOrders("VEH-0001", "CUS-0001", null, null);
        verify(repairOrderRepository).findByVehicle_CodeOrderByOpenedAtDesc("VEH-0001");

        service.findOrders(null, null, "MEC-001", RepairOrderStatus.OPEN);
        verify(repairOrderRepository).findDistinctByJobs_Mechanics_CodeOrderByOpenedAtDesc("MEC-001");

        service.findOrders(null, null, null, null);
        verify(repairOrderRepository).findByStatusInOrderByOpenedAtAsc(RepairOrderService.ACTIVE_STATUSES);
    }

    @Test
    void mechanicUpdatesTheirJobAndOnlyRealChangesAreAudited() {
        orderInProgress();
        actAs("engine1");

        RepairJob job = service.updateJob("RO-1001", 10L,
                new RepairJobUpdateRequest("Replace pads and discs", new BigDecimal("3")));

        assertThat(job.getDescription()).isEqualTo("Replace pads and discs");
        assertThat(job.getEstimatedHours()).isEqualByComparingTo("3.00");
        verify(auditService).recordFieldChange("RepairJob", "RO-1001/JOB-10", "estimatedHours",
                new BigDecimal("2.00"), new BigDecimal("3.00"), "engine1");
        verify(lockService).acquireFor("RepairJob", "RO-1001/JOB-10", "engine1");
    }

    @Test
    void receptionistCanUnassignAMechanicWithoutHours() {
        orderInProgress();
        actAs("reception1");

        RepairJob job = service.unassignMechanic("RO-1001", 10L, "MEC-001");

        assertThat(job.getMechanics()).isEmpty();
        verify(auditService).record("RepairJob", "RO-1001/JOB-10", AuditAction.UPDATED, "mechanics",
                "MEC-001", null, "reception1");
    }

    @Test
    void completedJobCanBeReopenedWhileTheOrderIsInProgress() {
        orderInProgress();
        TestData.logHours(order.getJobs().get(0), engineMechanic, "1");
        actAs("engine1");
        service.completeJob("RO-1001", 10L);

        RepairJob job = service.reopenJob("RO-1001", 10L);

        assertThat(job.isCompleted()).isFalse();
    }

    @Test
    void mechanicNotOnTheOrderCannotLockIt() {
        orderInProgress();
        Mechanic outsider = TestData.mechanic(3L, Specialty.ENGINE);
        linkUser(outsider, "engine2");
        actAs("engine2");

        assertThatThrownBy(() -> service.lockOrder("RO-1001"))
                .isInstanceOf(UnauthorizedActionException.class);
        verify(lockService, never()).acquire(any(), any());

        actAs("engine1");
        service.lockOrder("RO-1001");
        verify(lockService).acquire("RepairOrder", "RO-1001");
    }

    @Test
    void jobLockFollowsTheSpecialtyRule() {
        orderInProgress();
        actAs("body1");

        assertThatThrownBy(() -> service.lockJob("RO-1001", 10L))
                .isInstanceOf(UnauthorizedActionException.class);
        service.lockJob("RO-1001", 11L);

        verify(lockService).acquire("RepairJob", "RO-1001/JOB-11");
        verify(lockService, never()).acquire("RepairJob", "RO-1001/JOB-10");
    }

    @Test
    void workLogsOfAnUnknownOrderAreNotFound() {
        when(repairOrderRepository.findByCode("RO-9999")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service.getWorkLogs("RO-9999"))
                .isInstanceOf(RepairOrderNotFoundException.class);
    }

    // ---------- Removing a job added by mistake ----------

    @Test
    void receptionistRemovesAnEmptyJobAndItIsAudited() {
        actAs("reception1");
        orderInProgress();

        service.removeJob("RO-1001", 11L);

        assertThat(order.getJobs()).hasSize(1);
        verify(lockService).acquireFor(RepairOrderService.ORDER_LOCK, "RO-1001", "reception1");
        verify(auditService).record(eq("RepairOrder"), eq("RO-1001"), eq(AuditAction.UPDATED), eq("jobs"),
                any(), eq(null), eq("reception1"));
    }

    @Test
    void mechanicCannotRemoveAJob() {
        actAs("engine1");
        orderInProgress();

        assertThatThrownBy(() -> service.removeJob("RO-1001", 10L))
                .isInstanceOf(UnauthorizedActionException.class);
        assertThat(order.getJobs()).hasSize(2);
    }

    @Test
    void everyStatusChangeIsPublishedForOtherModules() {
        actAs("reception1");

        service.changeStatus("RO-1001", RepairOrderStatus.QUOTED);

        verify(eventPublisher).publishEvent(new RepairOrderStatusChanged(order, RepairOrderStatus.OPEN,
                RepairOrderStatus.QUOTED, "reception1"));
    }
}

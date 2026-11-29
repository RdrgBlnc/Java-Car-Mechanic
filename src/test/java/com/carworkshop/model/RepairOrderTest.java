package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.InvalidStatusTransitionException;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Business rules inside RepairOrder, RepairJob and WorkLog (no Spring, no database). */
class RepairOrderTest {

    private RepairOrder order;
    private Mechanic engineMechanic;
    private Mechanic bodyworkTech;

    @BeforeEach
    void setUp() {
        Customer customer = TestData.customer();
        order = TestData.repairOrder(TestData.vehicle(customer));
        engineMechanic = TestData.mechanic(1L, Specialty.ENGINE);
        bodyworkTech = TestData.mechanic(2L, Specialty.BODYWORK);
    }

    @Test
    void newOrderIsOpenWithNoJobs() {
        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.OPEN);
        assertThat(order.getCode()).isEqualTo("RO-1001");
        assertThat(order.getJobs()).isEmpty();
        assertThat(order.getTotalHours()).isEqualByComparingTo("0");
    }

    @Test
    void eachJobTypeRequiresItsOwnSpecialty() {
        assertThat(TestData.engineJob().getRequiredSpecialty()).isEqualTo(Specialty.ENGINE);
        assertThat(TestData.bodyworkJob().getRequiredSpecialty()).isEqualTo(Specialty.BODYWORK);
        assertThat(TestData.electricalJob().getRequiredSpecialty()).isEqualTo(Specialty.ELECTRICAL);
    }

    @Test
    void mechanicOfAnotherSpecialtyCannotBeAssigned() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);

        assertThatThrownBy(() -> job.assignMechanic(bodyworkTech))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("cannot be assigned to a ENGINE job");
    }

    @Test
    void severalMechanicsCanShareAnOrderAndHoursAreSplitPerMechanic() {
        Mechanic secondEngineMechanic = TestData.mechanic(3L, Specialty.ENGINE);
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        BodyworkJob bodywork = TestData.addJob(order, TestData.bodyworkJob(), 11L);
        engine.assignMechanic(engineMechanic);
        engine.assignMechanic(secondEngineMechanic);
        bodywork.assignMechanic(bodyworkTech);
        TestData.startWork(order);

        TestData.logHours(engine, engineMechanic, "2.5");
        TestData.logHours(engine, secondEngineMechanic, "1");
        TestData.logHours(bodywork, bodyworkTech, "3.25");

        assertThat(order.getAssignedMechanics()).hasSize(3);
        assertThat(order.getTotalHours()).isEqualByComparingTo("6.75");
        assertThat(order.getHoursByMechanic())
                .containsEntry("MEC-001", new BigDecimal("2.50"))
                .containsEntry("MEC-003", new BigDecimal("1.00"))
                .containsEntry("MEC-002", new BigDecimal("3.25"));
    }

    @Test
    void hoursCanOnlyBeLoggedWhileTheOrderIsInProgress() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);
        job.assignMechanic(engineMechanic);

        assertThatThrownBy(() -> TestData.logHours(job, engineMechanic, "1"))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("IN_PROGRESS");
    }

    @Test
    void hoursCannotBeLoggedByAnUnassignedMechanic() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);
        TestData.startWork(order);

        assertThatThrownBy(() -> TestData.logHours(job, engineMechanic, "1"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("not assigned");
    }

    @Test
    void invalidHoursAreRejected() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);
        job.assignMechanic(engineMechanic);
        TestData.startWork(order);

        assertThatThrownBy(() -> TestData.logHours(job, engineMechanic, "0"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> TestData.logHours(job, engineMechanic, "12.5"))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> job.logWork(engineMechanic, BigDecimal.ONE, NOW.toLocalDate().plusDays(1),
                null, NOW, "mechanic1"))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("future");
    }

    @Test
    void orderCanOnlyBeCompletedWhenEveryJobIsFinished() {
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        BodyworkJob bodywork = TestData.addJob(order, TestData.bodyworkJob(), 11L);
        engine.assignMechanic(engineMechanic);
        bodywork.assignMechanic(bodyworkTech);
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, "2");
        engine.markCompleted();

        assertThatThrownBy(() -> order.changeStatus(RepairOrderStatus.COMPLETED, NOW))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("unfinished jobs");

        TestData.logHours(bodywork, bodyworkTech, "3");
        bodywork.markCompleted();
        order.changeStatus(RepairOrderStatus.COMPLETED, NOW);

        assertThat(order.getStatus()).isEqualTo(RepairOrderStatus.COMPLETED);
        assertThat(order.getCompletedAt()).isEqualTo(NOW);
    }

    @Test
    void noJobsCanBeAddedToACompletedOrder() {
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        engine.assignMechanic(engineMechanic);
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, "1");
        engine.markCompleted();
        order.changeStatus(RepairOrderStatus.COMPLETED, NOW);

        assertThatThrownBy(() -> order.addJob(TestData.electricalJob()))
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void mechanicWithLoggedHoursCannotBeUnassigned() {
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        engine.assignMechanic(engineMechanic);
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, "1");

        assertThatThrownBy(() -> engine.unassignMechanic(engineMechanic))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("logged hours");
    }

    @Test
    void completedJobCannotBeEditedUntilItIsReopened() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);
        job.assignMechanic(engineMechanic);
        TestData.startWork(order);
        TestData.logHours(job, engineMechanic, "1");
        job.markCompleted();

        assertThatThrownBy(() -> job.updateDetails("Other work", BigDecimal.ONE))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("re-open");
        assertThatThrownBy(() -> TestData.logHours(job, engineMechanic, "1"))
                .isInstanceOf(InvalidStatusTransitionException.class);

        job.reopen();
        job.updateDetails("Other work", BigDecimal.ONE);
        assertThat(job.getDescription()).isEqualTo("Other work");
    }

    @Test
    void jobWithoutHoursCannotBeCompletedAndOpenJobCannotBeReopened() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);

        assertThatThrownBy(job::markCompleted)
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("no logged hours");
        assertThatThrownBy(job::reopen)
                .isInstanceOf(InvalidStatusTransitionException.class);
    }

    @Test
    void orderWithoutJobsCannotBeCompleted() {
        TestData.startWork(order);

        assertThatThrownBy(() -> order.changeStatus(RepairOrderStatus.COMPLETED, NOW))
                .isInstanceOf(InvalidStatusTransitionException.class)
                .hasMessageContaining("no jobs");
    }

    @Test
    void sameMechanicCannotBeAssignedTwiceAndInactiveMechanicsCannotBeAssigned() {
        EngineJob job = TestData.addJob(order, TestData.engineJob(), 10L);
        job.assignMechanic(engineMechanic);
        Mechanic retired = TestData.mechanic(4L, Specialty.ENGINE);
        retired.deactivate();

        assertThatThrownBy(() -> job.assignMechanic(engineMechanic))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("already assigned");
        assertThatThrownBy(() -> job.assignMechanic(retired))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("not active");
    }

    @Test
    void typeSpecificDetailsAreKept() {
        BodyworkJob bodywork = TestData.bodyworkJob();
        ElectricalJob electrical = new ElectricalJob("Diagnose", BigDecimal.ONE, " Lights ", " p0562 ");

        assertThat(bodywork.getBodyArea()).isEqualTo("Rear bumper");
        assertThat(bodywork.isPaintRequired()).isTrue();
        assertThat(electrical.getElectricalSystem()).isEqualTo("Lights");
        assertThat(electrical.getFaultCode()).isEqualTo("P0562");
        assertThat(electrical.getJobType()).isEqualTo("Electrical and electronics");
    }

    @Test
    void jobAddedByMistakeCanBeRemovedWhileNothingIsRecordedOnIt() {
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        BodyworkJob bodywork = TestData.addJob(order, TestData.bodyworkJob(), 11L);

        order.removeJob(bodywork);

        assertThat(order.getJobs()).containsExactly(engine);
    }

    @Test
    void jobWithLoggedHoursCannotBeRemoved() {
        EngineJob engine = TestData.addJob(order, TestData.engineJob(), 10L);
        engine.assignMechanic(engineMechanic);
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, "1.5");

        assertThatThrownBy(() -> order.removeJob(engine))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("cannot be removed");
        assertThat(order.getJobs()).hasSize(1);
    }
}

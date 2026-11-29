package com.carworkshop.repository;

import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.BusinessCode;
import com.carworkshop.model.Customer;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.RecordLock;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.Vehicle;
import com.carworkshop.model.enums.RepairOrderStatus;
import com.carworkshop.model.enums.Specialty;
import com.carworkshop.testdata.TestData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.dao.DataIntegrityViolationException;

import java.math.BigDecimal;
import java.util.List;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Checks the JPA mappings of Person B's entities against the real H2 database. */
@DataJpaTest
class RepairOrderRepositoryTest {

    @Autowired
    private TestEntityManager em;

    @Autowired
    private RepairOrderRepository repairOrders;

    @Autowired
    private RepairJobRepository repairJobs;

    @Autowired
    private WorkLogRepository workLogs;

    @Autowired
    private RecordLockRepository locks;

    @Test
    void savesAnOrderWithJobsOfDifferentTypesMechanicsAndHours() {
        Customer customer = em.persist(new Customer("John", "Smith", "+34 600 000 000",
                "john@example.com", "Madrid", NOW.toLocalDate()));
        Vehicle vehicle = em.persist(new Vehicle(customer, "1234ABC", "Seat", "Leon", 2019, 85_000, null));
        Mechanic engineMechanic = em.persist(new Mechanic("Carlos", "Garcia", Specialty.ENGINE, new BigDecimal("45")));
        Mechanic bodyworkTech = em.persist(new Mechanic("Ana", "Lopez", Specialty.BODYWORK, new BigDecimal("40")));
        engineMechanic.assignCode(BusinessCode.MECHANIC.format(engineMechanic.getId()));
        bodyworkTech.assignCode(BusinessCode.MECHANIC.format(bodyworkTech.getId()));

        RepairOrder order = new RepairOrder(vehicle, "Noise when braking and dent", NOW, "reception1");
        EngineJob engine = TestData.engineJob();
        BodyworkJob bodywork = TestData.bodyworkJob();
        order.addJob(engine);
        order.addJob(bodywork);
        engine.assignMechanic(engineMechanic);
        bodywork.assignMechanic(bodyworkTech);
        TestData.startWork(order);
        TestData.logHours(engine, engineMechanic, "2.5");
        TestData.logHours(bodywork, bodyworkTech, "1.25");
        order = repairOrders.save(order);
        order.assignCode(BusinessCode.REPAIR_ORDER.format(order.getId()));
        em.flush();
        em.clear();

        RepairOrder loaded = repairOrders.findByCode(order.getCode()).orElseThrow();
        assertThat(loaded.getJobs()).hasSize(2);
        assertThat(loaded.getJobs().get(0)).isInstanceOf(EngineJob.class);
        assertThat(loaded.getJobs().get(1)).isInstanceOf(BodyworkJob.class);
        assertThat(loaded.getTotalHours()).isEqualByComparingTo("3.75");
        assertThat(workLogs.findByJob_RepairOrder_CodeOrderByWorkDateAscIdAsc(order.getCode())).hasSize(2);

        List<RepairJob> engineJobs = repairJobs.findByMechanics_CodeOrderByIdAsc(engineMechanic.getCode());
        assertThat(engineJobs).singleElement().isInstanceOf(EngineJob.class);
        assertThat(repairOrders.findDistinctByJobs_Mechanics_CodeOrderByOpenedAtDesc(bodyworkTech.getCode()))
                .extracting(RepairOrder::getCode).containsExactly(order.getCode());
        assertThat(repairOrders.existsByVehicle_IdAndStatusIn(vehicle.getId(),
                List.of(RepairOrderStatus.IN_PROGRESS))).isTrue();
    }

    @Test
    void onlyOneLockRowCanExistPerRecord() {
        locks.saveAndFlush(TestData.lock("RO-1001", "mechanic1", NOW));

        assertThatThrownBy(() -> locks.saveAndFlush(TestData.lock("RO-1001", "mechanic2", NOW)))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void expiredLocksAreDeleted() {
        RecordLock old = locks.save(TestData.lock("RO-1001", "mechanic1", NOW.minusMinutes(20)));
        RecordLock fresh = locks.save(TestData.lock("RO-1002", "mechanic2", NOW.minusMinutes(5)));
        em.flush();

        int deleted = locks.deleteExpired(NOW);

        assertThat(deleted).isEqualTo(1);
        assertThat(locks.findById(old.getId())).isEmpty();
        assertThat(locks.findById(fresh.getId())).isPresent();
    }
}

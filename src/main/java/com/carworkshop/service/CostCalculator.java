package com.carworkshop.service;

import com.carworkshop.model.DomainValidation;
import com.carworkshop.model.Mechanic;
import com.carworkshop.model.PartUsage;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.WorkLog;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Collection;
import java.util.Comparator;

/**
 * The money rules of F6 in one place, with no database access, so they are easy to unit test.
 * All amounts are BigDecimal with 2 decimals (HALF_UP); never double.
 *
 * <ul>
 *   <li>Estimated labour = sum over jobs of estimated hours x rate. The rate is the highest hourly rate
 *       of the mechanics assigned to the job (a safe estimate), or the workshop's default labour rate
 *       ({@code workshop.default-labour-rate}) when nobody is assigned yet.</li>
 *   <li>Estimated parts = sum of PLANNED and RESERVED part lines.</li>
 *   <li>Actual labour = sum of every work log's hours x the mechanic's hourly rate ({@link WorkLog#getLabourCost()}).</li>
 *   <li>Actual parts = sum of CONSUMED part lines (at the price when they were added).</li>
 * </ul>
 */
@Component
public class CostCalculator {

    static final BigDecimal ZERO = new BigDecimal("0.00");

    private final BigDecimal defaultLabourRate;

    public CostCalculator(@Value("${workshop.default-labour-rate:45.00}") BigDecimal defaultLabourRate) {
        this.defaultLabourRate = DomainValidation.requirePositiveAmount(defaultLabourRate, "Default labour rate");
    }

    public BigDecimal estimatedLabour(RepairOrder order) {
        return order.getJobs().stream()
                .map(job -> job.getEstimatedHours().multiply(rateFor(job)))
                .reduce(ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
    }

    /** Highest hourly rate of the job's mechanics, or the default rate if none is assigned. */
    public BigDecimal rateFor(RepairJob job) {
        return job.getMechanics().stream()
                .map(Mechanic::getHourlyRate)
                .max(Comparator.naturalOrder())
                .orElse(defaultLabourRate);
    }

    public BigDecimal estimatedParts(Collection<PartUsage> usages) {
        return usages.stream()
                .filter(PartUsage::isEstimate)
                .map(PartUsage::getLineTotal)
                .reduce(ZERO, BigDecimal::add);
    }

    public BigDecimal actualLabour(RepairOrder order) {
        return order.getJobs().stream()
                .flatMap(job -> job.getWorkLogs().stream())
                .map(WorkLog::getLabourCost)
                .reduce(ZERO, BigDecimal::add);
    }

    public BigDecimal actualParts(Collection<PartUsage> usages) {
        return usages.stream()
                .filter(PartUsage::isConsumed)
                .map(PartUsage::getLineTotal)
                .reduce(ZERO, BigDecimal::add);
    }

    public BigDecimal actualTotal(RepairOrder order, Collection<PartUsage> usages) {
        return actualLabour(order).add(actualParts(usages));
    }

    public BigDecimal getDefaultLabourRate() {
        return defaultLabourRate;
    }
}

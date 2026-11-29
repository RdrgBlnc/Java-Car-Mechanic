package com.carworkshop.dto.response;

import com.carworkshop.model.BodyworkJob;
import com.carworkshop.model.ElectricalJob;
import com.carworkshop.model.EngineJob;
import com.carworkshop.model.RepairJob;
import com.carworkshop.model.enums.Specialty;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.util.List;

/** A job and its mechanics. Type-specific fields are left out of the JSON when they do not apply. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record RepairJobResponse(
        Long id,
        Specialty type,
        String typeLabel,
        String description,
        BigDecimal estimatedHours,
        BigDecimal loggedHours,
        boolean completed,
        List<MechanicSummary> mechanics,
        String component,
        String bodyArea,
        Boolean paintRequired,
        String electricalSystem,
        String faultCode
) {

    public record MechanicSummary(String code, String name, BigDecimal hours) {
    }

    public static RepairJobResponse from(RepairJob job) {
        List<MechanicSummary> mechanics = job.getMechanics().stream()
                .map(m -> new MechanicSummary(m.getCode(), m.getFullName(), job.getHoursOf(m)))
                .toList();
        String component = null;
        String bodyArea = null;
        Boolean paintRequired = null;
        String electricalSystem = null;
        String faultCode = null;
        if (job instanceof EngineJob engine) {
            component = engine.getComponent();
        } else if (job instanceof BodyworkJob bodywork) {
            bodyArea = bodywork.getBodyArea();
            paintRequired = bodywork.isPaintRequired();
        } else if (job instanceof ElectricalJob electrical) {
            electricalSystem = electrical.getElectricalSystem();
            faultCode = electrical.getFaultCode();
        }
        return new RepairJobResponse(job.getId(), job.getRequiredSpecialty(), job.getJobType(),
                job.getDescription(), job.getEstimatedHours(), job.getTotalHours(), job.isCompleted(),
                mechanics, component, bodyArea, paintRequired, electricalSystem, faultCode);
    }
}

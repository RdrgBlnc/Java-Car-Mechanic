package com.carworkshop.dto.response;

import com.carworkshop.model.PartUsage;
import com.carworkshop.model.enums.PartUsageStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** A part line on a job. costWarning is only present when the order is now above its approved quote. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record PartUsageResponse(
        Long id,
        String orderCode,
        Long jobId,
        String partCode,
        String partName,
        int quantity,
        BigDecimal unitPrice,
        BigDecimal lineTotal,
        PartUsageStatus status,
        LocalDateTime addedAt,
        String addedBy,
        String costWarning
) {

    public static PartUsageResponse from(PartUsage usage) {
        return from(usage, null);
    }

    public static PartUsageResponse from(PartUsage usage, String costWarning) {
        return new PartUsageResponse(
                usage.getId(),
                usage.getJob().getRepairOrder().getCode(),
                usage.getJob().getId(),
                usage.getPart().getCode(),
                usage.getPart().getName(),
                usage.getQuantity(),
                usage.getUnitPrice(),
                usage.getLineTotal(),
                usage.getStatus(),
                usage.getAddedAt(),
                usage.getAddedBy(),
                costWarning);
    }
}

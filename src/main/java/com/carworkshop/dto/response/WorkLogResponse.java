package com.carworkshop.dto.response;

import com.carworkshop.model.WorkLog;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record WorkLogResponse(
        Long id,
        Long jobId,
        String mechanicCode,
        String mechanicName,
        BigDecimal hours,
        LocalDate workDate,
        String notes,
        LocalDateTime loggedAt,
        String loggedBy
) {

    public static WorkLogResponse from(WorkLog log) {
        return new WorkLogResponse(
                log.getId(),
                log.getJob().getId(),
                log.getMechanic().getCode(),
                log.getMechanic().getFullName(),
                log.getHours(),
                log.getWorkDate(),
                log.getNotes(),
                log.getLoggedAt(),
                log.getLoggedBy());
    }
}

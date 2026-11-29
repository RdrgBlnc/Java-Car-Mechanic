package com.carworkshop.dto.response;

import com.carworkshop.model.RepairOrder;
import com.carworkshop.model.enums.RepairOrderStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record RepairOrderResponse(
        String code,
        String vehicleCode,
        String licensePlate,
        String customerCode,
        String customerName,
        String appointmentCode,
        String problemDescription,
        RepairOrderStatus status,
        LocalDateTime openedAt,
        String openedBy,
        LocalDateTime completedAt,
        BigDecimal totalHours,
        List<RepairJobResponse> jobs
) {

    public static RepairOrderResponse from(RepairOrder order) {
        return new RepairOrderResponse(
                order.getCode(),
                order.getVehicle().getCode(),
                order.getVehicle().getLicensePlate(),
                order.getCustomer().getCode(),
                order.getCustomer().getFullName(),
                order.getAppointment() == null ? null : order.getAppointment().getCode(),
                order.getProblemDescription(),
                order.getStatus(),
                order.getOpenedAt(),
                order.getOpenedBy(),
                order.getCompletedAt(),
                order.getTotalHours(),
                order.getJobs().stream().map(RepairJobResponse::from).toList());
    }
}

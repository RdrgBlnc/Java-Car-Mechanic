package com.carworkshop.dto.response;

import com.carworkshop.model.SparePart;

import java.math.BigDecimal;

public record SparePartResponse(
        String code,
        String partNumber,
        String name,
        BigDecimal unitPrice,
        int stockQuantity,
        int reservedQuantity,
        int availableQuantity,
        int reorderLevel,
        boolean lowStock,
        boolean active
) {

    public static SparePartResponse from(SparePart part) {
        return new SparePartResponse(
                part.getCode(),
                part.getPartNumber(),
                part.getName(),
                part.getUnitPrice(),
                part.getStockQuantity(),
                part.getReservedQuantity(),
                part.getAvailableQuantity(),
                part.getReorderLevel(),
                part.isLowStock(),
                part.isActive());
    }
}

package com.carworkshop.dto.response;

import com.carworkshop.model.Quote;
import com.carworkshop.model.enums.QuoteStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record QuoteResponse(
        String code,
        String orderCode,
        BigDecimal labourAmount,
        BigDecimal partsAmount,
        BigDecimal totalAmount,
        QuoteStatus status,
        LocalDateTime createdAt,
        String createdBy,
        LocalDateTime sentAt,
        LocalDateTime decidedAt,
        String decidedBy,
        String notes
) {

    public static QuoteResponse from(Quote quote) {
        return new QuoteResponse(
                quote.getCode(),
                quote.getRepairOrder().getCode(),
                quote.getLabourAmount(),
                quote.getPartsAmount(),
                quote.getTotalAmount(),
                quote.getStatus(),
                quote.getCreatedAt(),
                quote.getCreatedBy(),
                quote.getSentAt(),
                quote.getDecidedAt(),
                quote.getDecidedBy(),
                quote.getNotes());
    }
}

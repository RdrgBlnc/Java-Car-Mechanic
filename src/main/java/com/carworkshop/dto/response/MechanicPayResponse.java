package com.carworkshop.dto.response;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Mechanic pay for one completed and invoiced order (Appendix F): the eligible amount (the invoiced
 * labour), the rule applied, the pay for the whole order and each mechanic's share by hours.
 */
public record MechanicPayResponse(
        String orderCode,
        String invoiceCode,
        LocalDateTime completedAt,
        BigDecimal eligibleAmount,
        String rule,
        BigDecimal totalHours,
        BigDecimal orderPay,
        List<MechanicShareResponse> shares
) {
}

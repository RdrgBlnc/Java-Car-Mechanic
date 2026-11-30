package com.carworkshop.dto.response;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Pay worksheet for a period: every eligible order completed in it, and the total per mechanic. */
public record MechanicPayStatementResponse(
        LocalDate from,
        LocalDate to,
        String rule,
        List<MechanicPayResponse> orders,
        List<MechanicPayTotalResponse> totals,
        BigDecimal totalPay
) {
}

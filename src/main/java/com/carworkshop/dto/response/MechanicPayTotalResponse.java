package com.carworkshop.dto.response;

import java.math.BigDecimal;

/** What one mechanic earned in a period, over all their eligible orders. */
public record MechanicPayTotalResponse(
        String mechanicCode,
        String mechanicName,
        int orders,
        BigDecimal hours,
        BigDecimal pay
) {
}

package com.carworkshop.dto.response;

import java.math.BigDecimal;

/** One mechanic's part of the pay for one order: their hours and the money that goes with them. */
public record MechanicShareResponse(
        String mechanicCode,
        String mechanicName,
        BigDecimal hours,
        BigDecimal pay
) {
}

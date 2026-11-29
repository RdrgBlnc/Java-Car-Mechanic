package com.carworkshop.dto.response;

import com.carworkshop.model.Payment;
import com.carworkshop.model.enums.PaymentMethod;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record PaymentResponse(
        String code,
        String invoiceCode,
        BigDecimal amount,
        PaymentMethod method,
        String reference,
        LocalDateTime paidAt,
        String receivedBy
) {

    public static PaymentResponse from(Payment payment) {
        return new PaymentResponse(
                payment.getCode(),
                payment.getInvoice().getCode(),
                payment.getAmount(),
                payment.getMethod(),
                payment.getReference(),
                payment.getPaidAt(),
                payment.getReceivedBy());
    }
}

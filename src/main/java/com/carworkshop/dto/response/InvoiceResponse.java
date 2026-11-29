package com.carworkshop.dto.response;

import com.carworkshop.model.Invoice;
import com.carworkshop.model.enums.PaymentStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

public record InvoiceResponse(
        String code,
        String orderCode,
        String customerCode,
        String customerName,
        String quoteCode,
        BigDecimal quotedAmount,
        BigDecimal labourAmount,
        BigDecimal partsAmount,
        BigDecimal totalAmount,
        BigDecimal differenceFromQuote,
        boolean overQuoteAccepted,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount,
        PaymentStatus status,
        LocalDateTime issuedAt,
        String issuedBy,
        List<PaymentResponse> payments
) {

    public static InvoiceResponse from(Invoice invoice) {
        return new InvoiceResponse(
                invoice.getCode(),
                invoice.getRepairOrder().getCode(),
                invoice.getRepairOrder().getCustomer().getCode(),
                invoice.getRepairOrder().getCustomer().getFullName(),
                invoice.getQuote().getCode(),
                invoice.getQuotedAmount(),
                invoice.getLabourAmount(),
                invoice.getPartsAmount(),
                invoice.getTotalAmount(),
                invoice.getDifferenceFromQuote(),
                invoice.isOverQuoteAccepted(),
                invoice.getPaidAmount(),
                invoice.getOutstandingAmount(),
                invoice.getStatus(),
                invoice.getIssuedAt(),
                invoice.getIssuedBy(),
                invoice.getPayments().stream().map(PaymentResponse::from).toList());
    }
}

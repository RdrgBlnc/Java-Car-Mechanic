package com.carworkshop.dto.response;

import com.carworkshop.model.enums.RepairOrderStatus;
import com.fasterxml.jackson.annotation.JsonInclude;

import java.math.BigDecimal;

/**
 * Estimate vs actual for one repair order (F6), like Appendix E of the brief: quoted, actual,
 * invoiced and paid are different numbers.
 * <ul>
 *   <li>estimated*: today's estimate (job estimates x rate + planned/reserved parts).</li>
 *   <li>quoted*: the APPROVED quote, i.e. the customer's budget.</li>
 *   <li>actual*: hours logged x mechanic rate + parts used.</li>
 *   <li>remainingQuote = quoted - actual (negative = over the quote); differenceFromQuote = actual - quoted.</li>
 * </ul>
 * Fields that do not apply yet (no approved quote, no invoice) are left out.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record CostSummaryResponse(
        String orderCode,
        RepairOrderStatus orderStatus,
        BigDecimal estimatedLabour,
        BigDecimal estimatedParts,
        BigDecimal estimatedTotal,
        String quoteCode,
        BigDecimal quotedTotal,
        BigDecimal actualLabour,
        BigDecimal actualParts,
        BigDecimal actualTotal,
        BigDecimal differenceFromQuote,
        BigDecimal remainingQuote,
        boolean overQuote,
        String warning,
        String invoiceCode,
        BigDecimal invoicedTotal,
        BigDecimal paidAmount,
        BigDecimal outstandingAmount
) {
}

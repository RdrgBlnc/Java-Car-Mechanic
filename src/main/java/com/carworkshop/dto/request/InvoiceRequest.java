package com.carworkshop.dto.request;

/**
 * Optional body when issuing an invoice.
 * acceptOverQuote = true records that the customer agreed to pay more than the approved quote;
 * without it, an invoice above the quote is refused with 422.
 */
public record InvoiceRequest(Boolean acceptOverQuote) {

    public boolean overQuoteAccepted() {
        return Boolean.TRUE.equals(acceptOverQuote);
    }
}

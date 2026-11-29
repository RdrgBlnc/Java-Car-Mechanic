package com.carworkshop.exception;

public class QuoteNotFoundException extends ResourceNotFoundException {

    public QuoteNotFoundException(String quoteCode) {
        super("Quote", quoteCode);
    }
}

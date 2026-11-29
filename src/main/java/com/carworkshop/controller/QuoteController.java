package com.carworkshop.controller;

import com.carworkshop.dto.request.QuoteRequest;
import com.carworkshop.dto.response.QuoteResponse;
import com.carworkshop.service.QuoteService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** F6 quotes. create -> send -> approve / reject. */
@RestController
@RequestMapping("/api")
public class QuoteController {

    private final QuoteService quoteService;

    public QuoteController(QuoteService quoteService) {
        this.quoteService = quoteService;
    }

    /** Body optional: {"notes": "Valid for 15 days"} */
    @PostMapping("/repair-orders/{code}/quotes")
    @ResponseStatus(HttpStatus.CREATED)
    public QuoteResponse create(@PathVariable String code,
                                @Valid @RequestBody(required = false) QuoteRequest request) {
        return QuoteResponse.from(quoteService.createQuote(code, request == null ? null : request.notes()));
    }

    @GetMapping("/repair-orders/{code}/quotes")
    public List<QuoteResponse> listForOrder(@PathVariable String code) {
        return quoteService.listForOrder(code).stream().map(QuoteResponse::from).toList();
    }

    @GetMapping("/quotes/{quoteCode}")
    public QuoteResponse get(@PathVariable String quoteCode) {
        return QuoteResponse.from(quoteService.getQuote(quoteCode));
    }

    @PostMapping("/quotes/{quoteCode}/recalculate")
    public QuoteResponse recalculate(@PathVariable String quoteCode) {
        return QuoteResponse.from(quoteService.recalculate(quoteCode));
    }

    @PostMapping("/quotes/{quoteCode}/send")
    public QuoteResponse send(@PathVariable String quoteCode) {
        return QuoteResponse.from(quoteService.send(quoteCode));
    }

    @PostMapping("/quotes/{quoteCode}/approve")
    public QuoteResponse approve(@PathVariable String quoteCode) {
        return QuoteResponse.from(quoteService.approve(quoteCode));
    }

    /** Body optional: {"notes": "Too expensive"} */
    @PostMapping("/quotes/{quoteCode}/reject")
    public QuoteResponse reject(@PathVariable String quoteCode,
                                @Valid @RequestBody(required = false) QuoteRequest request) {
        return QuoteResponse.from(quoteService.reject(quoteCode, request == null ? null : request.notes()));
    }
}

package com.carworkshop.controller;

import com.carworkshop.dto.request.InvoiceRequest;
import com.carworkshop.dto.request.PaymentRequest;
import com.carworkshop.dto.response.InvoiceResponse;
import com.carworkshop.dto.response.PaymentResponse;
import com.carworkshop.service.InvoiceService;
import com.carworkshop.service.PaymentService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/** C4 invoices and payments. */
@RestController
@RequestMapping("/api")
public class InvoiceController {

    private final InvoiceService invoiceService;
    private final PaymentService paymentService;

    public InvoiceController(InvoiceService invoiceService, PaymentService paymentService) {
        this.invoiceService = invoiceService;
        this.paymentService = paymentService;
    }

    /** Body optional: {"acceptOverQuote": true} when the customer agreed to pay more than the quote. */
    @PostMapping("/repair-orders/{code}/invoice")
    @ResponseStatus(HttpStatus.CREATED)
    public InvoiceResponse create(@PathVariable String code,
                                  @RequestBody(required = false) InvoiceRequest request) {
        boolean accept = request != null && request.overQuoteAccepted();
        return InvoiceResponse.from(invoiceService.createInvoice(code, accept));
    }

    @GetMapping("/repair-orders/{code}/invoice")
    public InvoiceResponse getForOrder(@PathVariable String code) {
        return InvoiceResponse.from(invoiceService.getInvoiceForOrder(code));
    }

    /** GET /api/invoices  |  GET /api/invoices?outstanding=true */
    @GetMapping("/invoices")
    public List<InvoiceResponse> list(@RequestParam(defaultValue = "false") boolean outstanding) {
        return invoiceService.listInvoices(outstanding).stream().map(InvoiceResponse::from).toList();
    }

    @GetMapping("/invoices/{invoiceCode}")
    public InvoiceResponse get(@PathVariable String invoiceCode) {
        return InvoiceResponse.from(invoiceService.getInvoice(invoiceCode));
    }

    @PostMapping("/invoices/{invoiceCode}/payments")
    @ResponseStatus(HttpStatus.CREATED)
    public PaymentResponse pay(@PathVariable String invoiceCode, @Valid @RequestBody PaymentRequest request) {
        return PaymentResponse.from(paymentService.recordPayment(invoiceCode, request));
    }

    @GetMapping("/invoices/{invoiceCode}/payments")
    public List<PaymentResponse> payments(@PathVariable String invoiceCode) {
        return paymentService.listPayments(invoiceCode).stream().map(PaymentResponse::from).toList();
    }
}

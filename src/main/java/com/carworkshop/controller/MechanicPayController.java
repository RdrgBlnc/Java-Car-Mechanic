package com.carworkshop.controller;

import com.carworkshop.dto.request.PaymentRuleRequest;
import com.carworkshop.dto.response.MechanicPayResponse;
import com.carworkshop.dto.response.MechanicPayStatementResponse;
import com.carworkshop.dto.response.PaymentRuleResponse;
import com.carworkshop.service.MechanicPayService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

/** F7 mechanic pay: the payment rule, pay for one order and the pay worksheet for a period. */
@RestController
@RequestMapping("/api")
public class MechanicPayController {

    private final MechanicPayService mechanicPayService;

    public MechanicPayController(MechanicPayService mechanicPayService) {
        this.mechanicPayService = mechanicPayService;
    }

    @GetMapping("/mechanic-pay/rule")
    public PaymentRuleResponse getRule() {
        return PaymentRuleResponse.from(mechanicPayService.getCurrentRule());
    }

    /** {"type": "PERCENTAGE", "value": 60} or {"type": "FIXED_FEE", "value": 50.00}. FINANCE / ADMIN. */
    @PutMapping("/mechanic-pay/rule")
    public PaymentRuleResponse changeRule(@Valid @RequestBody PaymentRuleRequest request) {
        return PaymentRuleResponse.from(mechanicPayService.changeRule(request.type(), request.value()));
    }

    /** GET /api/mechanic-pay?from=2026-12-01&to=2026-12-31&mechanic=MEC-001 (all optional). */
    @GetMapping("/mechanic-pay")
    public MechanicPayStatementResponse statement(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to,
            @RequestParam(required = false) String mechanic) {
        return mechanicPayService.statement(from, to, mechanic);
    }

    @GetMapping("/repair-orders/{code}/mechanic-pay")
    public MechanicPayResponse forOrder(@PathVariable String code) {
        return mechanicPayService.calculateForOrder(code);
    }
}

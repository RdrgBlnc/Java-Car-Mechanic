package com.carworkshop.model;

import com.carworkshop.model.enums.PaymentMethod;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.optionalText;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requirePositiveAmount;
import static com.carworkshop.model.DomainValidation.requireText;

/** Money received from the customer for an invoice, e.g. PAY-0001. Never edited after it is recorded. */
@Entity
@Table(name = "payments")
public class Payment {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. PAY-0001. */
    @Column(unique = true, length = 20)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "invoice_id", nullable = false)
    private Invoice invoice;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentMethod method;

    /** Card receipt number, transfer reference... */
    @Column(length = 60)
    private String reference;

    @Column(nullable = false)
    private LocalDateTime paidAt;

    @Column(nullable = false, length = 40)
    private String receivedBy;

    /** Required by JPA only. */
    protected Payment() {
    }

    /** Created through Invoice.registerPayment, which checks the amount against what is owed. */
    Payment(Invoice invoice, BigDecimal amount, PaymentMethod method, String reference,
            LocalDateTime paidAt, String receivedBy) {
        this.invoice = requireNonNull(invoice, "Invoice");
        this.amount = requirePositiveAmount(amount, "Payment amount");
        this.method = requireNonNull(method, "Payment method");
        this.reference = optionalText(reference);
        this.paidAt = requireNonNull(paidAt, "Paid at");
        this.receivedBy = requireText(receivedBy, "Received by");
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Payment already has code " + this.code);
        }
        this.code = requireText(code, "Payment code");
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public Invoice getInvoice() {
        return invoice;
    }

    public BigDecimal getAmount() {
        return amount;
    }

    public PaymentMethod getMethod() {
        return method;
    }

    public String getReference() {
        return reference;
    }

    public LocalDateTime getPaidAt() {
        return paidAt;
    }

    public String getReceivedBy() {
        return receivedBy;
    }
}

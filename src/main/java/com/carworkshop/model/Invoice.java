package com.carworkshop.model;

import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.exception.OverpaymentException;
import com.carworkshop.model.enums.PaymentMethod;
import com.carworkshop.model.enums.PaymentStatus;
import jakarta.persistence.CascadeType;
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
import jakarta.persistence.OneToMany;
import jakarta.persistence.OneToOne;
import jakarta.persistence.OrderBy;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static com.carworkshop.model.DomainValidation.requireNonNegativeAmount;
import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requirePositiveAmount;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * The bill for a completed repair order (F6/C4), e.g. INV-0001. One invoice per order.
 * Its amounts are the ACTUAL costs (hours worked x rate + parts used), frozen when it is issued.
 *
 * Payments are registered here so the rules hold whoever calls: no zero or negative payments,
 * no overpayment, status PENDING -> PARTIALLY_PAID -> PAID. {@code @Version} stops two cashiers
 * from registering payments on the same invoice at the same moment (the second gets a 409).
 */
@Entity
@Table(name = "invoices")
public class Invoice {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Business ID shown to users, e.g. INV-0001. */
    @Column(unique = true, length = 20)
    private String code;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "repair_order_id", nullable = false, unique = true)
    private RepairOrder repairOrder;

    /** The approved quote the invoice is compared with. */
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "quote_id", nullable = false)
    private Quote quote;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal labourAmount;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal partsAmount;

    /** Copy of the approved quote total, so the report shows estimate vs actual even if quotes change. */
    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal quotedAmount;

    /** True when the actual cost was above the quote and the customer accepted the difference. */
    @Column(nullable = false)
    private boolean overQuoteAccepted;

    @Column(nullable = false, precision = 12, scale = 2)
    private BigDecimal paidAmount = new BigDecimal("0.00");

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentStatus status;

    @Column(nullable = false)
    private LocalDateTime issuedAt;

    @Column(nullable = false, length = 40)
    private String issuedBy;

    @OneToMany(mappedBy = "invoice", cascade = CascadeType.ALL, orphanRemoval = true)
    @OrderBy("id ASC")
    private List<Payment> payments = new ArrayList<>();

    @Version
    private long version;

    /** Required by JPA only. */
    protected Invoice() {
    }

    public Invoice(RepairOrder repairOrder, Quote quote, BigDecimal labourAmount, BigDecimal partsAmount,
                   boolean overQuoteAccepted, LocalDateTime issuedAt, String issuedBy) {
        this.repairOrder = requireNonNull(repairOrder, "Repair order");
        this.quote = requireNonNull(quote, "Quote");
        this.labourAmount = requireNonNegativeAmount(labourAmount, "Labour amount");
        this.partsAmount = requireNonNegativeAmount(partsAmount, "Parts amount");
        if (getTotalAmount().signum() <= 0) {
            throw new InvalidRequestException("Repair order " + repairOrder.getCode()
                    + " has no labour or parts to invoice");
        }
        this.quotedAmount = requireNonNegativeAmount(quote.getTotalAmount(), "Quoted amount");
        this.overQuoteAccepted = overQuoteAccepted;
        this.issuedAt = requireNonNull(issuedAt, "Issued at");
        this.issuedBy = requireText(issuedBy, "Issued by");
        this.status = PaymentStatus.PENDING;
    }

    public void assignCode(String code) {
        if (this.code != null) {
            throw new IllegalStateException("Invoice already has code " + this.code);
        }
        this.code = requireText(code, "Invoice code");
    }

    /**
     * Registers money received from the customer. 200 and 200.00 are the same amount:
     * every comparison uses compareTo, never equals.
     */
    public Payment registerPayment(BigDecimal amount, PaymentMethod method, String reference,
                                   LocalDateTime paidAt, String receivedBy) {
        BigDecimal paid = requirePositiveAmount(amount, "Payment amount");
        if (status == PaymentStatus.PAID) {
            throw new OverpaymentException("Invoice " + code + " is already fully paid");
        }
        BigDecimal outstanding = getOutstandingAmount();
        if (paid.compareTo(outstanding) > 0) {
            throw new OverpaymentException(code, paid, outstanding);
        }
        Payment payment = new Payment(this, paid, method, reference, paidAt, receivedBy);
        payments.add(payment);
        paidAmount = paidAmount.add(paid);
        status = getOutstandingAmount().signum() == 0 ? PaymentStatus.PAID : PaymentStatus.PARTIALLY_PAID;
        return payment;
    }

    public BigDecimal getTotalAmount() {
        return labourAmount.add(partsAmount);
    }

    public BigDecimal getOutstandingAmount() {
        return getTotalAmount().subtract(paidAmount);
    }

    /** Actual minus quoted: positive = more expensive than the quote. */
    public BigDecimal getDifferenceFromQuote() {
        return getTotalAmount().subtract(quotedAmount);
    }

    public boolean isPaid() {
        return status == PaymentStatus.PAID;
    }

    public Long getId() {
        return id;
    }

    public String getCode() {
        return code;
    }

    public RepairOrder getRepairOrder() {
        return repairOrder;
    }

    public Quote getQuote() {
        return quote;
    }

    public BigDecimal getLabourAmount() {
        return labourAmount;
    }

    public BigDecimal getPartsAmount() {
        return partsAmount;
    }

    public BigDecimal getQuotedAmount() {
        return quotedAmount;
    }

    public boolean isOverQuoteAccepted() {
        return overQuoteAccepted;
    }

    public BigDecimal getPaidAmount() {
        return paidAmount;
    }

    public PaymentStatus getStatus() {
        return status;
    }

    public LocalDateTime getIssuedAt() {
        return issuedAt;
    }

    public String getIssuedBy() {
        return issuedBy;
    }

    public List<Payment> getPayments() {
        return Collections.unmodifiableList(payments);
    }
}

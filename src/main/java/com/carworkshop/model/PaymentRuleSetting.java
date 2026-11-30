package com.carworkshop.model;

import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.service.pricing.PaymentRule;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

import static com.carworkshop.model.DomainValidation.requireNonNull;
import static com.carworkshop.model.DomainValidation.requireText;

/**
 * The mechanic payment rule finance has configured (F7). There is one row; every change is audited
 * by the service. The value is validated by building the {@link PaymentRule}, so an invalid rule
 * (negative, above 100%) can never be stored.
 */
@Entity
@Table(name = "payment_rule_settings")
public class PaymentRuleSetting {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private PaymentRuleType type;

    @Column(name = "rule_value", nullable = false, precision = 10, scale = 2)
    private BigDecimal value;

    @Column(nullable = false)
    private LocalDateTime changedAt;

    @Column(nullable = false, length = 40)
    private String changedBy;

    /** Two finance users changing the rule at the same moment: the second gets a 409. */
    @Version
    private long version;

    /** Required by JPA only. */
    protected PaymentRuleSetting() {
    }

    public PaymentRuleSetting(PaymentRuleType type, BigDecimal value, LocalDateTime changedAt, String changedBy) {
        change(type, value, changedAt, changedBy);
    }

    public void change(PaymentRuleType newType, BigDecimal newValue, LocalDateTime at, String by) {
        requireNonNull(newType, "Rule type");
        newType.toRule(newValue); // throws InvalidPaymentRuleException when the value is not valid
        this.type = newType;
        this.value = newValue.setScale(2, RoundingMode.HALF_UP); // same rounding as the rules
        this.changedAt = requireNonNull(at, "Changed at");
        this.changedBy = requireText(by, "Changed by");
    }

    public PaymentRule toRule() {
        return type.toRule(value);
    }

    public String describe() {
        return toRule().describe();
    }

    public Long getId() {
        return id;
    }

    public PaymentRuleType getType() {
        return type;
    }

    public BigDecimal getValue() {
        return value;
    }

    public LocalDateTime getChangedAt() {
        return changedAt;
    }

    public String getChangedBy() {
        return changedBy;
    }
}

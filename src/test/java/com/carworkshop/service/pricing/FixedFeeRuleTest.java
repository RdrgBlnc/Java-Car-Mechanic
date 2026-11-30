package com.carworkshop.service.pricing;

import com.carworkshop.exception.InvalidPaymentRuleException;
import com.carworkshop.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** D2: fixed-fee payment rule. */
class FixedFeeRuleTest {

    @Test
    void calculate_paysTheSameFeeWhateverTheAmount() {
        // Arrange
        PaymentRule rule = new FixedFeeRule(new BigDecimal("50"));

        // Act + Assert
        assertThat(rule.calculate(new BigDecimal("180.00"))).isEqualTo(new BigDecimal("50.00"));
        assertThat(rule.calculate(new BigDecimal("1200.00"))).isEqualTo(new BigDecimal("50.00"));
        assertThat(rule.calculate(BigDecimal.ZERO)).isEqualTo(new BigDecimal("50.00"));
    }

    @Test
    void feeIsKeptWithTwoDecimals() {
        assertThat(new FixedFeeRule(new BigDecimal("49.999")).fee()).isEqualTo(new BigDecimal("50.00"));
        assertThat(new FixedFeeRule(new BigDecimal("50"))).isEqualTo(new FixedFeeRule(new BigDecimal("50.00")));
        assertThat(new FixedFeeRule(new BigDecimal("50")).describe()).isEqualTo("fixed fee of 50.00 per order");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-20", "0", "0.004"})
    void rejectsFeeThatIsNotPositive(String fee) {
        assertThatThrownBy(() -> new FixedFeeRule(new BigDecimal(fee)))
                .isInstanceOf(InvalidPaymentRuleException.class)
                .hasMessageContaining("greater than 0");
    }

    @Test
    void rejectsMissingFee() {
        assertThatThrownBy(() -> new FixedFeeRule(null))
                .isInstanceOf(InvalidPaymentRuleException.class);
    }

    @Test
    void calculate_rejectsNegativeEligibleAmount() {
        PaymentRule rule = new FixedFeeRule(new BigDecimal("50"));

        assertThatThrownBy(() -> rule.calculate(new BigDecimal("-0.01")))
                .isInstanceOf(InvalidRequestException.class);
    }
}

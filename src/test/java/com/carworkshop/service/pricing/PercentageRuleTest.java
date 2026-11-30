package com.carworkshop.service.pricing;

import com.carworkshop.exception.InvalidPaymentRuleException;
import com.carworkshop.exception.InvalidRequestException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** D2: percentage payment rule. The numbers follow Appendix F of the brief (60% of 180 = 108). */
class PercentageRuleTest {

    @Test
    void calculate_appliesPercentageToEligibleAmount() {
        // Arrange
        PaymentRule rule = new PercentageRule(60);

        // Act
        BigDecimal pay = rule.calculate(new BigDecimal("180"));

        // Assert
        assertThat(pay).isEqualTo(new BigDecimal("108.00"));
    }

    @Test
    void calculate_roundsHalfUpToTwoDecimals() {
        PaymentRule rule = new PercentageRule(new BigDecimal("62.5"));

        // 62.5% of 99.99 = 62.49375
        assertThat(rule.calculate(new BigDecimal("99.99"))).isEqualTo(new BigDecimal("62.49"));
        // 62.5% of 0.99 = 0.61875
        assertThat(rule.calculate(new BigDecimal("0.99"))).isEqualTo(new BigDecimal("0.62"));
    }

    @Test
    void calculate_zeroEligibleAmountPaysNothing() {
        assertThat(new PercentageRule(60).calculate(BigDecimal.ZERO)).isEqualTo(new BigDecimal("0.00"));
    }

    @Test
    void hundredPercentIsTheHighestValidRate() {
        assertThat(new PercentageRule(100).calculate(new BigDecimal("120.00"))).isEqualTo(new BigDecimal("120.00"));
    }

    @Test
    void sameRateWrittenWithOrWithoutDecimalsIsTheSameRule() {
        assertThat(new PercentageRule(60)).isEqualTo(new PercentageRule(new BigDecimal("60.00")));
        assertThat(new PercentageRule(60).describe()).isEqualTo("60.00% of the eligible amount");
    }

    @ParameterizedTest
    @ValueSource(strings = {"-1", "-0.01", "0", "0.001"})
    void rejectsRateThatIsNotPositive(String percentage) {
        assertThatThrownBy(() -> new PercentageRule(new BigDecimal(percentage)))
                .isInstanceOf(InvalidPaymentRuleException.class)
                .hasMessageContaining("greater than 0");
    }

    @ParameterizedTest
    @ValueSource(strings = {"100.01", "101", "250"})
    void rejectsRateAboveHundredPercent(String percentage) {
        assertThatThrownBy(() -> new PercentageRule(new BigDecimal(percentage)))
                .isInstanceOf(InvalidPaymentRuleException.class)
                .hasMessageContaining("above 100");
    }

    @Test
    void rejectsMissingRate() {
        assertThatThrownBy(() -> new PercentageRule((BigDecimal) null))
                .isInstanceOf(InvalidPaymentRuleException.class);
    }

    @Test
    void calculate_rejectsNegativeEligibleAmount() {
        PaymentRule rule = new PercentageRule(60);

        assertThatThrownBy(() -> rule.calculate(new BigDecimal("-10")))
                .isInstanceOf(InvalidRequestException.class)
                .hasMessageContaining("cannot be negative");
    }
}

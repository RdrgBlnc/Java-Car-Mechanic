package com.carworkshop.model;

import com.carworkshop.exception.InvalidPaymentRuleException;
import com.carworkshop.exception.InvalidRequestException;
import com.carworkshop.model.enums.PaymentRuleType;
import com.carworkshop.service.pricing.FixedFeeRule;
import com.carworkshop.service.pricing.PercentageRule;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static com.carworkshop.testdata.TestData.NOW;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** D2/D3: the stored payment rule builds the right PaymentRule and never holds an invalid value. */
class PaymentRuleSettingTest {

    @Test
    void buildsThePaymentRuleOfItsType() {
        assertThat(new PaymentRuleSetting(PaymentRuleType.PERCENTAGE, new BigDecimal("60"), NOW, "finance1").toRule())
                .isEqualTo(new PercentageRule(60));
        assertThat(new PaymentRuleSetting(PaymentRuleType.FIXED_FEE, new BigDecimal("50"), NOW, "finance1").toRule())
                .isEqualTo(new FixedFeeRule(new BigDecimal("50.00")));
    }

    @Test
    void valueIsKeptWithTwoDecimals() {
        PaymentRuleSetting setting = new PaymentRuleSetting(PaymentRuleType.PERCENTAGE, new BigDecimal("62.5"), NOW, "finance1");

        assertThat(setting.getValue()).isEqualTo(new BigDecimal("62.50"));
        assertThat(setting.describe()).isEqualTo("62.50% of the eligible amount");
    }

    @Test
    void anInvalidChangeLeavesTheOldRuleUntouched() {
        PaymentRuleSetting setting = new PaymentRuleSetting(PaymentRuleType.PERCENTAGE, new BigDecimal("60"), NOW, "finance1");

        assertThatThrownBy(() -> setting.change(PaymentRuleType.PERCENTAGE, new BigDecimal("120"), NOW, "admin1"))
                .isInstanceOf(InvalidPaymentRuleException.class);
        assertThatThrownBy(() -> setting.change(PaymentRuleType.FIXED_FEE, new BigDecimal("-5"), NOW, "admin1"))
                .isInstanceOf(InvalidPaymentRuleException.class);
        assertThatThrownBy(() -> setting.change(null, new BigDecimal("50"), NOW, "admin1"))
                .isInstanceOf(InvalidRequestException.class);

        assertThat(setting.getType()).isEqualTo(PaymentRuleType.PERCENTAGE);
        assertThat(setting.getValue()).isEqualTo(new BigDecimal("60.00"));
        assertThat(setting.getChangedBy()).isEqualTo("finance1");
    }

    @Test
    void sameValueMeansDifferentThingsForEachType() {
        // 50 = 50% of the amount, or 50.00 per order
        assertThat(PaymentRuleType.PERCENTAGE.toRule(new BigDecimal("50")).calculate(new BigDecimal("300")))
                .isEqualTo(new BigDecimal("150.00"));
        assertThat(PaymentRuleType.FIXED_FEE.toRule(new BigDecimal("50")).calculate(new BigDecimal("300")))
                .isEqualTo(new BigDecimal("50.00"));
    }
}

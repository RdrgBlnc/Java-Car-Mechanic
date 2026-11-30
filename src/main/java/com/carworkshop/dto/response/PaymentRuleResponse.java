package com.carworkshop.dto.response;

import com.carworkshop.model.PaymentRuleSetting;
import com.carworkshop.model.enums.PaymentRuleType;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/** The mechanic payment rule in use. {@code defaultRule} = nobody has changed it yet (application.properties). */
public record PaymentRuleResponse(
        PaymentRuleType type,
        BigDecimal value,
        String description,
        boolean defaultRule,
        LocalDateTime changedAt,
        String changedBy
) {

    public static PaymentRuleResponse from(PaymentRuleSetting setting) {
        boolean isDefault = setting.getId() == null;
        return new PaymentRuleResponse(setting.getType(), setting.getValue(), setting.describe(), isDefault,
                isDefault ? null : setting.getChangedAt(), isDefault ? null : setting.getChangedBy());
    }
}

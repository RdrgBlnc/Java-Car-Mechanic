package com.carworkshop.repository;

import com.carworkshop.model.PaymentRuleSetting;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface PaymentRuleSettingRepository extends JpaRepository<PaymentRuleSetting, Long> {

    /** The configured rule (there is at most one row). */
    Optional<PaymentRuleSetting> findFirstByOrderByIdAsc();
}

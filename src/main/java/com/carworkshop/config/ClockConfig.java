package com.carworkshop.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Services ask for a Clock instead of calling LocalDateTime.now() directly,
 * so unit tests can use a fixed time (see TestData.fixedClock()).
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemDefaultZone();
    }
}

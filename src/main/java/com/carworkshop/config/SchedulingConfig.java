package com.carworkshop.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on @Scheduled methods: expired-lock clean-up (F8) and reminders (F4).
 * Intervals are set in application.properties (workshop.*).
 */
@Configuration
@EnableScheduling
public class SchedulingConfig {
}

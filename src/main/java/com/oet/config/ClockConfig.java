package com.oet.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * Single source of "now" so time-dependent rules (such as package expiry) can be tested with a fixed clock.
 * Always UTC: stored LocalDateTime values are UTC wall-clock time.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }
}

package com.dbu.noncafe.config;

import java.time.Clock;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class ClockConfig {
    /** Injected everywhere instead of Instant.now(), so time-based rules (OTP expiry) are testable. */
    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}

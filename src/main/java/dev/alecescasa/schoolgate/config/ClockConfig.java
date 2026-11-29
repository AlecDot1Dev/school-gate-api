package dev.alecescasa.schoolgate.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;

/**
 * "Now" comes from an injected Clock instead of Instant.now(), so tests can fix the time
 * (Clock.fixed) and check rules like "late after 07:45" without waiting for 07:46.
 */
@Configuration
public class ClockConfig {

    @Bean
    Clock clock() {
        return Clock.systemUTC();
    }
}

package dev.alecescasa.schoolgate.sis;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Configuration;
import org.springframework.resilience.annotation.EnableResilientMethods;

/** Turns on @Retryable (and binds the SIS settings). */
@Configuration
@EnableResilientMethods
@EnableConfigurationProperties(SisProperties.class)
public class SisConfig {
}

package dev.alecescasa.schoolgate.sis;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Where the outside school information system lives ("app.sis.base-url"). */
@Validated
@ConfigurationProperties(prefix = "app.sis")
public record SisProperties(@NotBlank String baseUrl) {
}

package dev.alecescasa.schoolgate.auth;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

/**
 * Typed settings bound from "app.jwt.*" in application.properties (or the JWT_SECRET env var).
 * {@code @Validated}: the app refuses to start if the secret is missing or too short.
 *
 * @param secret     HMAC-SHA256 signing key; at least 32 characters (256 bits)
 * @param issuer     written into every token and checked on the way back in
 * @param expiresIn  how long a token is valid
 */
@Validated
@ConfigurationProperties(prefix = "app.jwt")
public record JwtProperties(
        @NotNull @Size(min = 32) String secret,
        @NotNull String issuer,
        @NotNull Duration expiresIn) {
}

package ru.itmo.is.common.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/** Все настройки приложения (PLAYBOOK §4.3.1, M-13R). */
@ConfigurationProperties(prefix = "app")
@Validated
public record AppProperties(Jwt jwt, Cors cors, Booking booking, Health health) {

    public record Jwt(@NotBlank String secret,
                      @Min(60) long accessTtlSeconds,
                      @Min(1) long refreshTtlDays,
                      @NotBlank String issuer) {
    }

    public record Cors(@NotBlank String allowedOrigins) {
    }

    public record Booking(@Min(1000) long expireFixedDelayMs,
                          @Min(0) long expireInitialDelayMs) {
    }

    public record Health(@NotBlank String version) {
    }
}
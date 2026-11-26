package ru.itmo.is.m1;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.config.AppProperties;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-SYS-1 / AC-SYS-1, Module M1 (PLAYBOOK §9/M1 п.2, §10.5).
 *
 * <p>Проверяет: контекст поднимается на Testcontainers, {@code @ConfigurationPropertiesScan}
 * биндит {@link AppProperties} (C-05), {@code GET /api/health} публичен и отдаёт ISO-8601,
 * {@code /api/v3/api-docs} доступен (C-03).
 */
class ContextLoadsIT extends AbstractIntegrationTest {

    @Autowired
    private AppProperties appProperties;

    // Covers FR-SYS-1, AC-SYS-1, Module M1.
    @Test
    void healthEndpointIsPublicAndReportsUp() {
        var response = rest.getForEntity(url("/health"), String.class);

        assertThat(response.getStatusCode().value())
                .as("GET /api/health должен быть доступен без токена")
                .isEqualTo(200);

        var body = JsonBody.of(response);
        assertThat(body.text("$.status")).as("health.status").isEqualTo("UP");
        assertThat(body.text("$.version")).as("health.version (из app.health.version)")
                .isNotBlank();

        String timestamp = body.text("$.timestamp");
        assertThat(timestamp).as("health.timestamp").isNotNull();
        assertThat(timestamp)
                .as("AC-CROSS-3: timestamp в ISO-8601 без таймзоны")
                .matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?");
        assertThat(timestamp).as("время без 'Z' (LocalDateTime)").doesNotEndWith("Z");
    }

    // Covers C-05 (@ConfigurationPropertiesScan), Module M1.
    @Test
    void applicationPropertiesAreBound() {
        assertThat(appProperties).as("бин AppProperties (@ConfigurationPropertiesScan)").isNotNull();
        assertThat(appProperties.jwt().accessTtlSeconds()).isEqualTo(900L);
        assertThat(appProperties.jwt().refreshTtlDays()).isEqualTo(7L);
        assertThat(appProperties.jwt().secret()).as("app.jwt.secret (тестовый)").isNotBlank();
        assertThat(appProperties.jwt().secret().getBytes(java.nio.charset.StandardCharsets.UTF_8).length)
                .as("секрет HS256 не короче 32 байт (§6.2)")
                .isGreaterThanOrEqualTo(32);
        assertThat(appProperties.jwt().issuer()).isEqualTo("winter-rental");
        assertThat(appProperties.cors().allowedOrigins()).contains("http://localhost:4200");
        assertThat(appProperties.booking().expireFixedDelayMs()).isEqualTo(86_400_000L);
        assertThat(appProperties.booking().expireInitialDelayMs()).isEqualTo(86_400_000L);
        assertThat(appProperties.health().version()).isNotBlank();
    }

    // Covers C-03 (springdoc 3.x), NFR-14, Module M1.
    @Test
    void openApiDocumentIsAvailable() {
        var response = rest.getForEntity(url("/v3/api-docs"), String.class);

        assertThat(response.getStatusCode().value())
                .as("GET /api/v3/api-docs должен отдавать 200")
                .isEqualTo(200);

        var body = JsonBody.of(response);
        assertThat(body.text("$.openapi")).as("документ OpenAPI содержит поле openapi")
                .isNotBlank();
    }
}
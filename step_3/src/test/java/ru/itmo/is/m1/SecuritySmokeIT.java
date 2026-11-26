package ru.itmo.is.m1;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-1, AC-CROSS-5, REQ A-5, M-14, Module M1 (PLAYBOOK §9-M1 п.9, §10.5).
 *
 * <p>Только {@code TestRestTemplate} и полные {@code /api/...} пути (M-13).
 */
class SecuritySmokeIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    // Covers AC-CROSS-1: 401 + application/problem+json + поля RFC 7807.
    @Test
    void inventoryRequiresAuthentication() {
        var response = rest.getForEntity(url("/inventory"), String.class);

        assertThat(response.getStatusCode().value())
                .as("GET /api/inventory без токена должен давать 401")
                .isEqualTo(401);
        assertThat(response.getHeaders().getContentType())
                .as("ошибка должна быть application/problem+json")
                .isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.type")).isEqualTo("about:blank");
        assertThat(body.text("$.title")).isEqualTo("Unauthorized");
        assertThat(body.intValue("$.status")).as("status в теле = HTTP-статус").isEqualTo(401);
        assertThat(body.text("$.code")).isEqualTo("UNAUTHORIZED");
        assertThat(body.text("$.detail")).isNotBlank();
        assertThat(body.text("$.instance"))
                .as("instance содержит context-path /api (D-01)")
                .isEqualTo("/api/inventory");
    }

    // Covers REQ A-5 / FR-SYS-1: публичный путь без токена.
    @Test
    void healthIsPublic() {
        assertThat(rest.getForEntity(url("/health"), String.class).getStatusCode().value())
                .isEqualTo(200);
    }

    // Covers REQ A-5: невалидный Authorization на публичном пути не даёт 401.
    @Test
    void invalidAuthorizationOnPublicEndpointIsIgnored() {
        var response = rest.exchange(url("/health"), HttpMethod.GET,
                new HttpEntity<>(bearer("not-a-jwt")), String.class);

        assertThat(response.getStatusCode().value())
                .as("A-5: на публичных путях Authorization игнорируется")
                .isEqualTo(200);
    }

    // Covers §6.4 п.2: битая подпись → 401 UNAUTHORIZED (не TOKEN_EXPIRED).
    @Test
    void invalidTokenGivesUnauthorizedCode() {
        var response = rest.exchange(url("/inventory"), HttpMethod.GET,
                new HttpEntity<>(bearer("not-a-jwt")), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(401);
        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("UNAUTHORIZED");
    }

    // Covers AC-CROSS-5 / NFR-7 / §6.7.
    @Test
    void corsPreflightIsAllowed() {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://localhost:4200");
        headers.setAccessControlRequestMethod(HttpMethod.GET);
        headers.setAccessControlRequestHeaders(List.of("authorization"));

        var response = rest.exchange(url("/inventory"), HttpMethod.OPTIONS,
                new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode().value())
                .as("preflight OPTIONS должен быть разрешён")
                .isEqualTo(200);
        assertThat(response.getHeaders().getAccessControlAllowOrigin())
                .isEqualTo("http://localhost:4200");

        List<String> allowedHeaders = response.getHeaders().getAccessControlAllowHeaders();
        assertThat(allowedHeaders).as("Access-Control-Allow-Headers").isNotNull().isNotEmpty();
        assertThat(allowedHeaders.stream().map(header -> header.toLowerCase(java.util.Locale.ROOT)))
                .as("NFR-7: заголовок authorization должен быть разрешён")
                .contains("authorization");
    }

    // Covers M-14: /error открыт, контейнерный error-dispatch не превращается в 401/редирект.
    @Test
    void errorEndpointDoesNotRequireAuthentication() {
        var response = rest.getForEntity(url("/error"), String.class);

        assertThat(response.getStatusCode().value())
                .as("M-14: /error не должен требовать аутентификации")
                .isNotEqualTo(401);
        assertThat(response.getStatusCode().value())
                .as("/error не должен редиректить на форму входа")
                .isNotEqualTo(302);
    }

    private static HttpHeaders bearer(String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return headers;
    }
}
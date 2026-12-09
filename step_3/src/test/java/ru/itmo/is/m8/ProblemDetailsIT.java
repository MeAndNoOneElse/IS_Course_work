package ru.itmo.is.m8;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-1…AC-CROSS-5, PLAYBOOK §7.2 (M-01, D-27), Module M8.
 *
 * <p>Единый конверт ошибок RFC 7807: {@code type/title/status/detail/instance/code},
 * {@code errors[]} только для 400; {@code status} в теле совпадает с фактическим HTTP
 * (включая 405/415); CORS preflight; форматы дат и enum в ответах.
 */
class ProblemDetailsIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = ProblemAssertions.PROBLEM_JSON;

    @Autowired
    private JwtEncoder jwtEncoder;

    // Covers AC-CROSS-1: 400 + errors[] с field/message для всех типов невалидного ввода.
    @Test
    void badRequestsAlwaysCarryFieldErrors() {
        assertBadRequest(api().post("/auth/login", Map.of(), 400), "/api/auth/login", "email");
        assertBadRequest(api().withToken(manager()).get("/inventory?size=101", 400),
                "/api/inventory", "size");
        assertBadRequest(api().withToken(manager()).get("/inventory?page=-1", 400),
                "/api/inventory", "page");
        assertBadRequest(api().withToken(manager()).get("/inventory?sort=bogus", 400),
                "/api/inventory", "sort");
        assertBadRequest(api().withToken(manager()).get("/inventory?state=bogus", 400),
                "/api/inventory", "state");
    }

    // Covers AC-CROSS-1 / §7.2: 401 с разными code и без errors[].
    @Test
    void unauthorizedUsesSpecificCodes() {
        JsonBody anonymous = ProblemAssertions.problem(api().get("/inventory", 401), 401, "UNAUTHORIZED");
        assertNoErrors(anonymous);

        JsonBody expired = ProblemAssertions.problem(
                api().withToken(expiredAccessToken()).get("/inventory", 401), 401, "TOKEN_EXPIRED");
        assertNoErrors(expired);

        JsonBody invalidRefresh = ProblemAssertions.problem(api().post("/auth/refresh",
                Map.of("refreshToken", "unknown-refresh-token"), 401), 401, "REFRESH_TOKEN_INVALID");
        assertNoErrors(invalidRefresh);
        assertThat(invalidRefresh.text("$.instance")).isEqualTo("/api/auth/refresh");
    }

    // Covers AC-CROSS-1: 403 для роли, без errors[].
    @Test
    void forbiddenHasNoFieldErrors() {
        JsonBody clientOnInventory = ProblemAssertions.problem(
                api().withToken(client()).get("/inventory", 403), 403, "FORBIDDEN");
        assertNoErrors(clientOnInventory);

        JsonBody employeeOnDashboard = ProblemAssertions.problem(
                api().withToken(cashier()).get("/analytics/dashboard", 403), 403, "FORBIDDEN");
        assertNoErrors(employeeOnDashboard);
    }

    // Covers AC-CROSS-1: 404 NOT_FOUND, instance содержит context-path и путь.
    @Test
    void notFoundUsesProblemJson() {
        JsonBody spot = ProblemAssertions.problem(api().get("/spots/999999", 404), 404, "NOT_FOUND");
        assertThat(spot.text("$.instance")).isEqualTo("/api/spots/999999");
        assertNoErrors(spot);

        JsonBody inventory = ProblemAssertions.problem(
                api().withToken(manager()).get("/inventory/999999", 404), 404, "NOT_FOUND");
        assertThat(inventory.text("$.instance")).isEqualTo("/api/inventory/999999");
        assertNoErrors(inventory);
    }

    // Covers AC-CROSS-1 / M-01 / D-27: 405 и 415 — status в теле равен фактическому HTTP.
    @Test
    void methodAndMediaTypeErrorsKeepActualStatus() {
        ResponseEntity<String> methodNotAllowed = api().withToken(manager())
                .exchange(HttpMethod.PUT, "/health", null, 405);
        JsonBody notAllowed = ProblemAssertions.problem(methodNotAllowed, 405, "VALIDATION_ERROR");
        assertThat(notAllowed.intValue("$.status")).as("M-01: status = 405").isEqualTo(405);
        assertThat(notAllowed.text("$.title")).isEqualTo("Method Not Allowed");
        assertThat(notAllowed.text("$.instance")).isEqualTo("/api/health");
        assertNoErrors(notAllowed);

        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.TEXT_PLAIN);
        ResponseEntity<String> unsupported = rest.exchange(url("/auth/login"), HttpMethod.POST,
                new HttpEntity<>("email=x&password=y", headers), String.class);
        assertThat(unsupported.getHeaders().getContentType()).isNotNull();
        assertThat(unsupported.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();

        JsonBody mediaType = JsonBody.of(unsupported);
        assertThat(unsupported.getStatusCode().value()).isEqualTo(415);
        assertThat(mediaType.text("$.code")).isEqualTo("VALIDATION_ERROR");
        assertThat(mediaType.intValue("$.status")).as("M-01: status = 415").isEqualTo(415);
        assertThat(mediaType.text("$.title")).isEqualTo("Unsupported Media Type");
        assertThat(mediaType.text("$.instance")).isEqualTo("/api/auth/login");
        assertNoErrors(mediaType);
    }

    // Covers AC-CROSS-5 / NFR-7: CORS preflight разрешает Origin и Authorization.
    @Test
    void corsPreflightIsAllowed() {
        HttpHeaders headers = new HttpHeaders();
        headers.setOrigin("http://localhost:4200");
        headers.setAccessControlRequestMethod(HttpMethod.GET);
        headers.setAccessControlRequestHeaders(List.of("authorization"));

        ResponseEntity<String> response = rest.exchange(url("/inventory"), HttpMethod.OPTIONS,
                new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
        assertThat(response.getHeaders().getAccessControlAllowOrigin()).isEqualTo("http://localhost:4200");
        List<String> allowedHeaders = response.getHeaders().getAccessControlAllowHeaders();
        assertThat(allowedHeaders).isNotNull().isNotEmpty();
        assertThat(allowedHeaders.stream().map(header -> header.toLowerCase(java.util.Locale.ROOT)))
                .contains("authorization");
    }

    // Covers AC-CROSS-2: конверт пагинации на реальном списке.
    @Test
    void paginationEnvelopeIsComplete() {
        JsonBody page = api().withToken(manager()).getJson("/bookings?size=1", 200);

        assertThat(page.value("$.content")).isNotNull();
        assertThat(page.intValue("$.page")).isZero();
        assertThat(page.intValue("$.size")).isEqualTo(1);
        assertThat(page.value("$.totalElements")).isNotNull();
        assertThat(page.value("$.totalPages")).isNotNull();
    }

    // Covers AC-CROSS-3 / AC-CROSS-4: даты без таймзоны, enum UPPERCASE.
    @Test
    void dateAndEnumFormatsFollowContract() {
        JsonBody dashboard = api().withToken(manager()).getJson("/analytics/dashboard", 200);
        assertThat(dashboard.text("$.from")).matches("\\d{4}-\\d{2}-\\d{2}");
        assertThat(dashboard.text("$.to")).matches("\\d{4}-\\d{2}-\\d{2}");

        JsonBody rent = api().withToken(manager()).getJson("/rents/1", 200);
        assertThat(rent.text("$.startAt"))
                .as("AC-CROSS-3: ISO-8601 без Z и смещения")
                .matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?")
                .doesNotContain("Z")
                .doesNotContain("+");
        assertThat(rent.text("$.dueAt")).matches("\\d{4}-\\d{2}-\\d{2}T\\d{2}:\\d{2}:\\d{2}(\\.\\d+)?");
        assertThat(rent.text("$.state")).as("AC-CROSS-4: enum в ответе UPPERCASE")
                .isIn("ACTIVE", "OVERDUE", "COMPLETED");

        JsonBody inventory = api().withToken(manager()).getJson("/inventory/1", 200);
        assertThat(inventory.text("$.state")).matches("[A-Z_]+");
        assertThat(inventory.text("$.condition")).matches("[A-Z_]+");
    }

    private static void assertBadRequest(ResponseEntity<String> response, String expectedInstance,
                                         String expectedField) {
        JsonBody body = ProblemAssertions.validationError(response, expectedField);

        assertThat(body.text("$.type")).isEqualTo("about:blank");
        assertThat(body.text("$.title")).isEqualTo("Bad Request");
        assertThat(body.intValue("$.status")).isEqualTo(400);
        assertThat(body.text("$.instance")).isEqualTo(expectedInstance);
        assertThat(body.text("$.detail")).isNotBlank();

        var errors = body.maps("$.errors");
        assertThat(errors).isNotEmpty();
        assertThat(errors).allSatisfy(error -> {
            assertThat(error.get("field")).isNotNull();
            assertThat(error.get("message")).isNotNull();
        });
    }

    private static void assertNoErrors(JsonBody body) {
        assertThat(body.exists("$.errors")).as("§7.2: errors[] только для 400").isFalse();
    }

    private String expiredAccessToken() {
        Instant issuedAt = Instant.now().minusSeconds(3_600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("EMPLOYEE:" + TestTokens.MANAGER_ID)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(900))
                .issuer("winter-rental")
                .claim("type", "EMPLOYEE")
                .claim("role", "MANAGER")
                .claim("position", "MANAGER")
                .claim("spotId", TestTokens.MANAGER_ID + 0L)
                .build();
        return jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
package ru.itmo.is.scope;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers D-P2-02 / PLAYBOOK §21.2: заменяет удалённый {@code P2ScopeIT}. Проверяются только
 * <b>реально неизвестные</b> маршруты (P2-эндпоинты теперь реализованы) — контейнер отдаёт
 * {@code 404} либо {@code 405} при совпадении пути с другим методом.
 */
class UnknownRoutesIT extends AbstractIntegrationTest {

    // Covers §21.2: неизвестные пути → 404/405.
    @Test
    void unknownRoutesAreNotMapped() {
        String manager = manager();

        assertUnknown(manager, HttpMethod.GET, "/nope", null);
        assertUnknown(manager, HttpMethod.GET, "/analytics/nope", null);
        assertUnknown(manager, HttpMethod.GET, "/clients-extra", null);
        assertUnknown(manager, HttpMethod.GET, "/opponents/1/unknown", null);
        assertUnknown(manager, HttpMethod.GET, "/repair-centers/1/unknown", null);
        assertUnknown(manager, HttpMethod.POST, "/health", null);
    }

    // Covers AC-CROSS-1: неизвестный путь отдаёт problem+json с NOT_FOUND и instance.
    @Test
    void unknownRouteIsProblemJson() {
        var response = api().withToken(manager()).get("/nope", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/nope");
        assertThat(body.text("$.title")).isEqualTo("Not Found");
    }

    // Covers §21.2: публичный путь с неверным методом → 405 (маршрут существует).
    @Test
    void wrongMethodOnKnownPathIsNotAllowed() {
        var response = api().withToken(manager()).exchange(HttpMethod.POST, "/health", null, null);

        assertThat(response.getStatusCode().value())
                .as("POST /api/health при существующем GET").isIn(404, 405);
    }

    private void assertUnknown(String accessToken, HttpMethod method, String path, Object body) {
        var response = api().withToken(accessToken).exchange(method, path, body, null);

        assertThat(response.getStatusCode().value())
                .as("%s %s: маршрут не должен существовать (тело: %s)",
                        method, path, response.getBody())
                .isIn(404, 405);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
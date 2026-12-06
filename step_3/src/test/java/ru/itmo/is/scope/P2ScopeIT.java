package ru.itmo.is.scope;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers P1-01 / PLAYBOOK §16.5: единый P2-scope. Маршруты P2 не реализуются вообще —
 * {@code 404} от контейнера (или {@code 405} при совпадении пути), заглушек и DTO нет.
 *
 * <p>P1-пути здесь намеренно <b>не</b> проверяются как отсутствующие: они реализуются
 * модулями M9–M13.
 */
class P2ScopeIT extends AbstractIntegrationTest {

    // Covers §14.1/§16.5: P2-маршруты отсутствуют.
    @Test
    void p2RoutesAreAbsent() {
        String manager = manager();

        // GET /clients*
        assertAbsent(manager, HttpMethod.GET, "/clients", null);
        assertAbsent(manager, HttpMethod.GET, "/clients/1", null);
        assertAbsent(manager, HttpMethod.GET, "/clients/1/history", null);

        // /opponents*
        assertAbsent(manager, HttpMethod.GET, "/opponents", null);
        assertAbsent(manager, HttpMethod.POST, "/opponents",
                Map.of("orgName", "Конкурент", "address", "ул. Новая, 1"));
        assertAbsent(manager, HttpMethod.PATCH, "/opponents/1", Map.of("orgName", "Конкурент"));
        assertAbsent(manager, HttpMethod.DELETE, "/opponents/1", null);
        assertAbsent(manager, HttpMethod.GET, "/opponents/1/prices", null);
        assertAbsent(manager, HttpMethod.PUT, "/opponents/1/prices",
                List.of(Map.of("inventoryTypeId", 1, "size", 160, "amount", 2000)));

        // Repair centers: только CRUD — P2 (GET /repair-centers — P1, реализуется в M9)
        assertAbsent(manager, HttpMethod.POST, "/repair-centers", Map.of("address", "Промзона, 5"));
        assertAbsent(manager, HttpMethod.PATCH, "/repair-centers/1", Map.of("address", "Промзона, 5"));
        assertAbsent(manager, HttpMethod.DELETE, "/repair-centers/1", null);

        // Analytics P2
        assertAbsent(manager, HttpMethod.POST, "/analytics/forecast/refresh", null);
        assertAbsent(manager, HttpMethod.GET,
                "/analytics/pricing-recommendation?spotId=1&typeId=1", null);
    }

    // Covers §5.4 REQ: P2-операции не должны быть доступны даже MANAGER (нет заглушек с фиктивным ответом).
    @Test
    void p2RoutesDoNotReturnSuccessfulResponses() {
        String manager = manager();

        for (HttpMethod method : List.of(HttpMethod.GET, HttpMethod.POST,
                HttpMethod.PATCH, HttpMethod.DELETE, HttpMethod.PUT)) {
            var response = api().withToken(manager).exchange(method, "/clients", null, null);

            assertThat(response.getStatusCode().value())
                    .as("%s /api/clients: P2 не реализуется (тело: %s)", method, response.getBody())
                    .isIn(404, 405);
        }
    }

    private void assertAbsent(String accessToken, HttpMethod method, String path, Object body) {
        var response = api().withToken(accessToken).exchange(method, path, body, null);

        assertThat(response.getStatusCode().value())
                .as("%s %s: P2-маршрут не должен существовать (тело: %s)",
                        method, path, response.getBody())
                .isIn(404, 405);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
package ru.itmo.is.m4;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers REQ §5.2/§5.4 (scope P0), PLAYBOOK §1.3/§9 M4: P1-операции инвентаря
 * ({@code history}, {@code pricing}, {@code attention}, {@code repair-recommendation})
 * не реализуются — маршрутов нет (404) либо метод не поддерживается (405). Заглушек быть не должно.
 */
class InventoryScopeIT extends AbstractIntegrationTest {

    // Covers FR-INV-6…9 — отложены (P1).
    @Test
    void p1InventoryOperationsAreAbsent() {
        String manager = manager();

        assertAbsent(manager, HttpMethod.GET, "/inventory/5/history", null);
        assertAbsent(manager, HttpMethod.PUT, "/inventory/5/pricing", Map.of("spotId", 1, "price", 1000));
        assertAbsent(manager, HttpMethod.GET, "/inventory/5/repair-recommendation", null);
    }

    /**
     * {@code GET /inventory/attention} может быть перехвачен маршрутом {@code /inventory/{id}}
     * и дать 400 (нечисловой id) — это допустимо: важно, что эндпоинт не реализован.
     */
    @Test
    void attentionOperationIsAbsent() {
        var response = api().withToken(manager())
                .exchange(HttpMethod.GET, "/inventory/attention", null, null);

        assertThat(response.getStatusCode().value())
                .as("FR-INV-8 — P1; 404/405 либо 400 из-за совпадения с /inventory/{id}; тело: %s",
                        response.getBody())
                .isIn(400, 404, 405);
    }

    private void assertAbsent(String accessToken, HttpMethod method, String path, Object body) {
        var response = api().withToken(accessToken).exchange(method, path, body, null);

        assertThat(response.getStatusCode().value())
                .as("%s %s не должен быть реализован в P0 (тело: %s)", method, path, response.getBody())
                .isIn(404, 405);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
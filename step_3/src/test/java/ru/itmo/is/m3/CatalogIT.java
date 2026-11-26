package ru.itmo.is.m3;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-1, FR-CAT-2, FR-CAT-6, AC-CAT-1, AC-CAT-2, AC-CROSS-4, Module M3
 * (PLAYBOOK §8.2 Catalog, §8.4, §9/M3).
 *
 * <p>Все три endpoint публичны ({@code security: []} в openapi.yaml, REQ A-5).
 */
class CatalogIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    // Covers FR-CAT-1, AC-CAT-1: массив без пагинации, сортировка по id.
    @Test
    void spotsArePublicAndSortedById() {
        var response = rest.getForEntity(url("/spots"), String.class);

        assertThat(response.getStatusCode().value())
                .as("GET /api/spots без токена")
                .isEqualTo(200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();

        JsonBody body = JsonBody.of(response);
        List<Map<String, Object>> spots = body.maps("$");

        assertThat(spots).as("FR-CAT-1: все точки без обёртки пагинации").hasSize(3);
        assertThat(spots.stream().map(spot -> ((Number) spot.get("id")).longValue()).toList())
                .as("сортировка по id")
                .containsExactly(1L, 2L, 3L);
        assertThat(spots.get(0).get("address")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(spots.get(1).get("address")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(spots.get(2).get("address")).isEqualTo("ул. Ветреная, 7 (Курорт Гамма)");
    }

    // Covers FR-CAT-2: карточка точки.
    @Test
    void spotByIdIsReturned() {
        JsonBody body = api().getJson("/spots/2", 200);

        assertThat(body.longValue("$.id")).isEqualTo(2L);
        assertThat(body.text("$.address")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
    }

    // Covers FR-CAT-2, AC-CAT-2: несуществующая точка → 404 NOT_FOUND.
    @Test
    void unknownSpotIsNotFound() {
        var response = api().get("/spots/999999", 404);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("NOT_FOUND");
        assertThat(body.intValue("$.status")).isEqualTo(404);
        assertThat(body.text("$.instance")).isEqualTo("/api/spots/999999");
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();
    }

    // Covers FR-CAT-6, AC-CAT-1, AC-CROSS-4: сортировка по name, durabilityDays из INTERVAL.
    @Test
    void inventoryTypesArePublicAndSortedByName() {
        var response = rest.getForEntity(url("/inventory-types"), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);

        JsonBody body = JsonBody.of(response);
        List<Map<String, Object>> types = body.maps("$");

        assertThat(types).as("FR-CAT-6: без пагинации").hasSize(3);
        assertThat(types.stream().map(type -> ((Number) type.get("id")).longValue()).toList())
                .as("сортировка по name: Лыжи горные, Сноуборд жесткий, Шлем защитный")
                .containsExactly(2L, 1L, 3L);
        assertThat(types.stream().map(type -> String.valueOf(type.get("name"))).toList())
                .containsExactly("Лыжи горные", "Сноуборд жесткий", "Шлем защитный");

        assertThat(durabilityDays(types, 1L)).as("INTERVAL '2 years' → 730 дней").isEqualTo(730L);
        assertThat(durabilityDays(types, 2L)).as("INTERVAL '3 years' → 1095 дней").isEqualTo(1095L);
        assertThat(durabilityDays(types, 3L)).as("INTERVAL '5 years' → 1825 дней").isEqualTo(1825L);
    }

    // Covers REQ A-5: невалидный Authorization на публичных catalog-endpoint'ах игнорируется.
    @Test
    void invalidAuthorizationOnPublicCatalogEndpointsIsIgnored() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("not-a-jwt");

        var spots = rest.exchange(url("/spots"), HttpMethod.GET, new HttpEntity<>(headers), String.class);
        var types = rest.exchange(url("/inventory-types"), HttpMethod.GET, new HttpEntity<>(headers), String.class);

        assertThat(spots.getStatusCode().value()).as("A-5: GET /api/spots").isEqualTo(200);
        assertThat(types.getStatusCode().value()).as("A-5: GET /api/inventory-types").isEqualTo(200);
    }

    /**
     * Covers REQ §5.4 / PLAYBOOK M1 §1.3: P1/P2-операции справочников не реализуются в P0 —
     * маршрутов нет вовсе (404 от контейнера) либо метод не поддерживается (405). Заглушек быть
     * не должно, поэтому 2xx/403 здесь считаются нарушением.
     */
    @Test
    void absentCatalogOperationsAreNotImplemented() {
        String managerToken = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        assertAbsent(managerToken, HttpMethod.POST, "/spots", Map.of("address", "ул. Новая, 1"));
        assertAbsent(managerToken, HttpMethod.PATCH, "/spots/1", Map.of("address", "ул. Новая, 1"));
        assertAbsent(managerToken, HttpMethod.DELETE, "/spots/1", null);
        assertAbsent(managerToken, HttpMethod.POST, "/inventory-types", Map.of("name", "Палки"));
        assertAbsent(managerToken, HttpMethod.PATCH, "/inventory-types/1", Map.of("name", "Палки"));
        assertAbsent(managerToken, HttpMethod.DELETE, "/inventory-types/1", null);
        assertAbsent(managerToken, HttpMethod.GET, "/repair-centers", null);   // P1
        assertAbsent(managerToken, HttpMethod.GET, "/opponents", null);        // P2
    }

    private void assertAbsent(String accessToken, HttpMethod method, String path, Object body) {
        var response = api().withToken(accessToken).exchange(method, path, body, null);

        assertThat(response.getStatusCode().value())
                .as("%s %s не должен быть реализован в P0 (тело: %s)", method, path, response.getBody())
                .isIn(404, 405);
    }

    private static Long durabilityDays(List<Map<String, Object>> types, long typeId) {
        return types.stream()
                .filter(type -> ((Number) type.get("id")).longValue() == typeId)
                .map(type -> (Number) type.get("durabilityDays"))
                .filter(java.util.Objects::nonNull)
                .map(Number::longValue)
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет типа id=" + typeId + " в GET /inventory-types"));
    }
}
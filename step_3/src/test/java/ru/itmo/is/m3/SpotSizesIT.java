package ru.itmo.is.m3;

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
 * Covers FR-AVL-3, AC-AVL-5, OQ-5, Module M3 (PLAYBOOK §8.2 Availability, §9/M3).
 *
 * <p>Размеры берутся по всем предметам точки — любое состояние (OQ-5): inventory 1 (rented),
 * 2 (booked), 5 (available) и 6 (rented) — все числятся на точке 1.
 */
class SpotSizesIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    // Covers AC-AVL-5: возрастающий список различных размеров типа 1 на точке 1.
    @Test
    void sizesForSpotOneTypeOneAreAscending() {
        List<Double> sizes = sizes("/spots/1/sizes?typeId=1");

        assertThat(sizes)
                .as("AC-AVL-5 / OQ-5: 155 (inventory 1 rented, 5 available) и 160 (inventory 2 booked)")
                .containsExactly(155.0, 160.0);
    }

    // Covers AC-AVL-5 / OQ-5: состояние предмета не фильтруется — inventory 6 (rented) виден.
    @Test
    void sizesIncludeRentedInventoryItems() {
        List<Double> sizes = sizes("/spots/1/sizes?typeId=2");

        assertThat(sizes)
                .as("OQ-5: inventory 6 (type 2, size 170, rented) числится на точке 1")
                .containsExactly(170.0);
    }

    // Covers AC-AVL-5: пустой массив допустим, если предметов такого типа на точке нет.
    @Test
    void sizesAreEmptyWhenNoInventoryOfType() {
        assertThat(sizes("/spots/1/sizes?typeId=3"))
                .as("на точке 1 нет предметов типа 3")
                .isEmpty();
        assertThat(sizes("/spots/2/sizes?typeId=1"))
                .as("на точке 2 нет предметов типа 1")
                .isEmpty();
    }

    // Covers FR-AVL-3 / §8.3: typeId обязателен → 400 VALIDATION_ERROR (field=typeId).
    @Test
    void missingTypeIdIsValidationError() {
        var response = api().get("/spots/1/sizes", 400);

        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("VALIDATION_ERROR");
        assertThat(body.intValue("$.status")).isEqualTo(400);
        var fields = body.maps("$.errors").stream()
                .map(item -> String.valueOf(item.get("field")))
                .toList();
        assertThat(fields).as("errors[] содержит typeId")
                .anySatisfy(field -> assertThat(field).containsIgnoringCase("typeId"));
    }

    // Covers OQ-5: единственный 404 — несуществующая точка.
    @Test
    void unknownSpotIsNotFound() {
        var response = api().get("/spots/999999/sizes?typeId=1", 404);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/spots/999999/sizes");
    }

    // Covers REQ A-5: публичный endpoint не реагирует на невалидный Authorization.
    @Test
    void sizesArePublic() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("not-a-jwt");

        var response = rest.exchange(url("/spots/1/sizes?typeId=1"), HttpMethod.GET,
                new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
    }

    private List<Double> sizes(String path) {
        JsonBody body = api().getJson(path, 200);
        List<Double> sizes = body.list("$").stream()
                .map(value -> ((Number) value).doubleValue())
                .toList();
        assertThat(sizes).as("AC-AVL-5: сортировка по возрастанию")
                .isSortedAccordingTo(Double::compareTo);
        return sizes;
    }
}
package ru.itmo.is.m4;

import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-2, PLAYBOOK §8.1 (пагинация и sort, M-01R, M-17), Module M4.
 *
 * <p>{@code page} 0-based, {@code size} 1..100, {@code sort} — только {@code GET /inventory},
 * белый список {@code id,size,state,condition,wearPercent}, default {@code id,asc}; отсутствие
 * параметра ≠ пустая строка.
 */
class InventoryPaginationIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR (не «зажимаются»).
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        assertValidationError(manager, "/inventory?size=101", "size");
        assertValidationError(manager, "/inventory?size=0", "size");
        assertValidationError(manager, "/inventory?page=-1", "page");
    }

    // Covers §8.1 (M-01R): семантика sort — отсутствие, пустое значение, несколько значений.
    @Test
    void sortParameterIsValidated() {
        String manager = manager();

        assertValidationError(manager, "/inventory?sort=bogus", "sort");
        assertValidationError(manager, "/inventory?sort=", "sort");
        assertValidationError(manager, "/inventory?sort=id&sort=size", "sort");
        assertValidationError(manager, "/inventory?sort=id,sideways", "sort");
    }

    // Covers §8.1: отсутствие sort → default id,asc.
    @Test
    void defaultSortIsIdAscending() {
        assertThat(ids(list(manager(), "/inventory?size=100")))
                .containsExactly(1L, 2L, 3L, 4L, 5L, 6L);
    }

    // Covers §8.1: sort=id эквивалентно sort=id,asc.
    @Test
    void explicitIdSortIsAscending() {
        assertThat(ids(list(manager(), "/inventory?sort=id&size=100")))
                .containsExactly(1L, 2L, 3L, 4L, 5L, 6L);
    }

    // Covers §8.1: sort=size,desc.
    @Test
    void sortBySizeDescending() {
        List<Double> sizes = list(manager(), "/inventory?sort=size,desc&size=100").maps("$.content").stream()
                .map(item -> ((Number) item.get("size")).doubleValue())
                .toList();

        assertThat(sizes).containsExactly(175.0, 170.0, 170.0, 160.0, 155.0, 155.0);
    }

    // Covers §8.1: wearPercent маппится в bookingPercent (белый список).
    @Test
    void sortByWearPercentMapsToBookingPercent() {
        List<Double> wear = list(manager(), "/inventory?sort=wearPercent,asc&size=100").maps("$.content").stream()
                .map(item -> ((Number) item.get("wearPercent")).doubleValue())
                .toList();

        assertThat(wear).containsExactly(0.0, 5.0, 10.0, 15.0, 20.0, 25.0);
    }

    // Covers AC-CROSS-2 / §8.4: конверт страницы и его поля.
    @Test
    void pageMetadataMatchesRequestedPage() {
        JsonBody body = list(manager(), "/inventory?page=1&size=2&sort=id,asc");

        List<Map<String, Object>> content = body.maps("$.content");
        assertThat(ids(content)).as("page 1 при сортировке по id").containsExactly(3L, 4L);
        assertThat(body.intValue("$.page")).isEqualTo(1);
        assertThat(body.intValue("$.size")).isEqualTo(2);
        assertThat(((Number) body.value("$.totalElements")).longValue()).isEqualTo(6L);
        assertThat(body.intValue("$.totalPages")).isEqualTo(3);
    }

    // Covers AC-CROSS-2: size=100 — верхняя допустимая граница.
    @Test
    void maximumPageSizeIsAccepted() {
        JsonBody body = list(manager(), "/inventory?size=100");

        assertThat(body.maps("$.content")).hasSize(6);
        assertThat(body.intValue("$.size")).isEqualTo(100);
    }

    private void assertValidationError(String accessToken, String path, String expectedField) {
        var response = api().withToken(accessToken).get(path, 400);
        ProblemAssertions.validationError(response, expectedField);
    }

    private JsonBody list(String accessToken, String path) {
        var response = api().withToken(accessToken).exchange(
                org.springframework.http.HttpMethod.GET, path, null, 200);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType()
                .isCompatibleWith(MediaType.APPLICATION_JSON)).isTrue();
        return JsonBody.of(response);
    }

    private static List<Long> ids(JsonBody body) {
        return ids(body.maps("$.content"));
    }

    private static List<Long> ids(List<Map<String, Object>> content) {
        return content.stream()
                .map(item -> ((Number) item.get("id")).longValue())
                .toList();
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
package ru.itmo.is.m3;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AVL-2, AC-AVL-4, Module M3 (PLAYBOOK §8.2 Availability, §9/M3, §6.1).
 *
 * <p>Фикстуры {@code db/reset.sql}: на точке 1 доступен только inventory 5 (type 1, size 155),
 * inventory 2 (type 1, size 160) — {@code booked}, inventory 1/6 — {@code rented},
 * inventory 4 (spot 2) — {@code needs_repair}/{@code damaged}.
 */
class StockSummaryIT extends AbstractIntegrationTest {

    // Covers AC-AVL-4: без spotId — вся сеть, с spotId — только выбранная точка.
    @Test
    void networkSummaryContainsEverySpotWithAvailableItems() {
        long spotTwoInventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (2, 165.0, 'available', 'good', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (2, ?)", spotTwoInventoryId);

        List<Map<String, Object>> network = rows("/stock-summary");
        assertThat(network).isNotEmpty();
        assertThat(network.stream().map(row -> ((Number) row.get("spotId")).longValue()).distinct().toList())
                .as("AC-AVL-4: без spotId возвращаются строки по всем точкам с available-предметами")
                .containsExactlyInAnyOrder(1L, 2L);

        List<Map<String, Object>> spotOne = rows("/stock-summary?spotId=1");
        assertThat(spotOne).isNotEmpty();
        assertThat(spotOne).allSatisfy(row ->
                assertThat(((Number) row.get("spotId")).longValue()).isEqualTo(1L));

        List<Map<String, Object>> spotTwo = rows("/stock-summary?spotId=2");
        assertThat(spotTwo).isNotEmpty();
        assertThat(spotTwo).allSatisfy(row ->
                assertThat(((Number) row.get("spotId")).longValue()).isEqualTo(2L));
        assertThat(spotTwo.stream().map(row -> ((Number) row.get("size")).doubleValue()).toList())
                .contains(165.0);
    }

    // Covers AC-AVL-4: booked/rented/needs_repair/damaged не входят в availableCount.
    @Test
    void availableCountIgnoresNonAvailableStates() {
        List<Map<String, Object>> rows = rows("/stock-summary");

        Optional<Map<String, Object>> size155 = findRow(rows, 1L, 1L, 155.0);
        assertThat(size155).as("(spot 1, type 1, size 155) есть строка").isPresent();
        assertThat(((Number) size155.orElseThrow().get("availableCount")).longValue())
                .as("C-01R: только inventory 5 (inventory 1 — rented)")
                .isEqualTo(1L);
        assertThat(((Number) size155.orElseThrow().get("typeId")).longValue()).isEqualTo(1L);
        assertThat(size155.orElseThrow().get("spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(size155.orElseThrow().get("typeName")).isEqualTo("Сноуборд жесткий");

        assertThat(findRow(rows, 1L, 1L, 160.0))
                .as("inventory 2 в booked — строка не должна появляться (availableCount = 0)")
                .isEmpty();
        assertThat(findRow(rows, 2L, 2L, 175.0))
                .as("inventory 4 в needs_repair/damaged — не учитывается")
                .isEmpty();
        assertThat(findRow(rows, 1L, 2L, 170.0))
                .as("inventory 6 в rented — не учитывается")
                .isEmpty();

        assertThat(rows("/stock-summary?spotId=2"))
                .as("на точке 2 в базовой фикстуре нет доступных предметов")
                .isEmpty();
    }

    // Covers REQ A-5: публичный endpoint не реагирует на невалидный Authorization.
    @Test
    void stockSummaryIsPublic() {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth("not-a-jwt");

        var response = rest.exchange(url("/stock-summary"), HttpMethod.GET,
                new HttpEntity<>(headers), String.class);

        assertThat(response.getStatusCode().value()).isEqualTo(200);
    }

    private List<Map<String, Object>> rows(String path) {
        JsonBody body = api().getJson(path, 200);
        return body.maps("$");
    }

    private static Optional<Map<String, Object>> findRow(List<Map<String, Object>> rows,
                                                         long spotId, long typeId, double size) {
        return rows.stream()
                .filter(row -> ((Number) row.get("spotId")).longValue() == spotId)
                .filter(row -> ((Number) row.get("typeId")).longValue() == typeId)
                .filter(row -> ((Number) row.get("size")).doubleValue() == size)
                .findFirst();
    }
}
package ru.itmo.is.m1;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers C-01 / C-01R, Module M1 (PLAYBOOK §10.3.1, §10.5).
 *
 * <p>Проверяет обязательные фикстуры {@code db/reset.sql}: inventory 1 = rented,
 * inventory 5 свободен и размещён на точке 1 с тарифом 1500, stock-summary для
 * (spot 1, type 1, size 155) учитывает только available-предметы (count = 1),
 * rent 2 просрочена по часам БД.
 */
class SeedFixtureIT extends AbstractIntegrationTest {

    // Covers C-01R, Module M1.
    @Test
    void inventoryOneIsRented() {
        Map<String, Object> row = jdbc().queryForMap(
                "SELECT type, size, state::text AS state, condition::text AS condition, bookingpercent "
                        + "FROM inventory WHERE id = 1");

        assertThat(((Number) row.get("type")).longValue()).isEqualTo(1L);
        assertThat(((Number) row.get("size")).floatValue()).isEqualTo(155f);
        assertThat(row.get("state")).as("C-01R: inventory 1 должен быть rented").isEqualTo("rented");
        assertThat(row.get("condition")).isEqualTo("good");
        assertThat(((Number) row.get("bookingpercent")).floatValue()).isEqualTo(10f);

        assertThat(jdbc().queryForObject(
                "SELECT COUNT(*) FROM rent WHERE id = 1 AND inventoryid = 1 AND state = 'active'",
                Long.class)).isEqualTo(1L);
    }

    // Covers C-01 / C-01R, Module M1.
    @Test
    void inventoryFiveIsAvailableAndPlaced() {
        Map<String, Object> row = jdbc().queryForMap(
                "SELECT type, size, state::text AS state, condition::text AS condition, bookingpercent "
                        + "FROM inventory WHERE id = 5");

        assertThat(((Number) row.get("type")).longValue()).isEqualTo(1L);
        assertThat(((Number) row.get("size")).floatValue()).isEqualTo(155f);
        assertThat(row.get("state")).as("inventory 5 — свободный предмет для брони/выдачи")
                .isEqualTo("available");
        assertThat(row.get("condition")).isEqualTo("good");
        assertThat(((Number) row.get("bookingpercent")).floatValue()).isEqualTo(5f);

        assertThat(jdbc().queryForObject(
                "SELECT COUNT(*) FROM instock WHERE spotid = 1 AND inventoryid = 5",
                Long.class)).as("InStock(1, 5)").isEqualTo(1L);
        assertThat(jdbc().queryForObject(
                "SELECT price FROM pricing WHERE spotid = 1 AND inventoryid = 5",
                Float.class)).as("Pricing(5, 1) = 1500.0").isEqualTo(1500f);
    }

    // Covers AC-CROSS-5-инвариант C-01R: stock-summary считает только available (§4.5 FR-AVL-2).
    @Test
    void stockSummaryCountsOnlyAvailableInventory() {
        var response = rest.getForEntity(url("/stock-summary?spotId=1"), String.class);
        assertThat(response.getStatusCode().value()).isEqualTo(200);

        List<Map<String, Object>> rows = JsonBody.of(response).maps("$");
        Map<String, Object> row = rows.stream()
                .filter(entry -> ((Number) entry.get("typeId")).longValue() == 1L)
                .filter(entry -> ((Number) entry.get("size")).doubleValue() == 155.0d)
                .findFirst()
                .orElseThrow(() -> new AssertionError(
                        "stock-summary для spot 1 не содержит (type 1, size 155); ответ: " + response.getBody()));

        assertThat(((Number) row.get("availableCount")).longValue())
                .as("C-01R: учитывается только inventory 5 (inventory 1 rented, inventory 2 booked)")
                .isEqualTo(1L);
    }

    // Covers AC-RNT-6 (фикстура), Module M1.
    @Test
    void rentTwoIsOverdueByDatabaseClock() {
        Map<String, Object> rent = jdbc().queryForMap(
                "SELECT state::text AS state, (startat + duration) < LOCALTIMESTAMP AS overdue "
                        + "FROM rent WHERE id = 2");

        assertThat(rent.get("state")).as("в БД overdue не пишется — состояние active").isEqualTo("active");
        assertThat(rent.get("overdue")).as("startat + duration < now → вычисляемый OVERDUE")
                .isEqualTo(Boolean.TRUE);

        assertThat(jdbc().queryForObject(
                "SELECT (startat + duration) > LOCALTIMESTAMP FROM rent WHERE id = 1",
                Boolean.class)).as("rent 1 ещё не просрочена").isTrue();
    }
}
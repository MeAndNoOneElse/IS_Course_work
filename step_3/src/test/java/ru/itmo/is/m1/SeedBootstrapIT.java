package ru.itmo.is.m1;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.PostgresSupport;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers C-01 / C-01R, §10.3.0, Module M1 — чистый bootstrap (не {@code reset.sql}).
 *
 * <p>Проверяет результат накатывания step-2 схемы + {@code 01_migration.sql} + {@code 02_seed.sql}
 * в пустую схему: seed обязан создать ровно один свободный предмет {@code type=1,size=155},
 * размещённый на точке 1 с тарифом 1500 (без этого AC-BKG-1/AC-RNT-1 невыполнимы).
 * Основная public-схема не затрагивается: {@code @BeforeEach} из базы продолжает работать.
 */
class SeedBootstrapIT extends AbstractIntegrationTest {

    private static final String SCHEMA = "bootstrap_check";

    // Covers §10.3.0 / D-31, Module M1.
    @Test
    void cleanBootstrapSeedProvidesAvailableItem() {
        PostgresSupport.bootstrapSchema(SCHEMA);
        try {
            Long availableItems = jdbc().queryForObject(
                    "SELECT COUNT(*) FROM " + SCHEMA + ".inventory "
                            + "WHERE type = 1 AND size = 155.0 AND state = 'available'",
                    Long.class);
            assertThat(availableItems)
                    .as("§10.3.0: после чистого seed ровно один свободный предмет (type=1, size=155)")
                    .isEqualTo(1L);

            Map<String, Object> item = jdbc().queryForMap(
                    "SELECT id, condition::text AS condition, bookingpercent FROM " + SCHEMA + ".inventory "
                            + "WHERE type = 1 AND size = 155.0 AND state = 'available'");
            assertThat(item.get("condition")).as("Condition свободного предмета").isEqualTo("good");
            assertThat(((Number) item.get("bookingpercent")).floatValue()).isEqualTo(5f);
            long inventoryId = ((Number) item.get("id")).longValue();

            assertThat(jdbc().queryForObject(
                    "SELECT COUNT(*) FROM " + SCHEMA + ".instock WHERE spotid = 1 AND inventoryid = ?",
                    Long.class, inventoryId))
                    .as("свободный предмет размещён на точке 1")
                    .isEqualTo(1L);
            assertThat(jdbc().queryForObject(
                    "SELECT price FROM " + SCHEMA + ".pricing WHERE spotid = 1 AND inventoryid = ?",
                    Float.class, inventoryId))
                    .as("тариф точки 1 для свободного предмета")
                    .isEqualTo(1500f);

            // Демо-учётки и уведомление менеджера приходят из seed, а не из reset.sql.
            assertThat(jdbc().queryForObject(
                    "SELECT COUNT(*) FROM " + SCHEMA + ".employee "
                            + "WHERE lower(email) = 'manager@demo.ru' AND passwordhash IS NOT NULL",
                    Long.class)).isEqualTo(1L);
            assertThat(jdbc().queryForObject(
                    "SELECT COUNT(*) FROM " + SCHEMA + ".addressto a "
                            + "JOIN " + SCHEMA + ".employee e ON e.id = a.employeeid "
                            + "WHERE lower(e.email) = 'manager@demo.ru'",
                    Long.class)).isEqualTo(1L);

            // Миграция применилась: Rent.StartAt вместо Rent.Date (D-06).
            assertThat(jdbc().queryForObject(
                    "SELECT COUNT(*) FROM information_schema.columns "
                            + "WHERE table_schema = ? AND table_name = 'rent' AND column_name = 'startat'",
                    Long.class, SCHEMA)).isEqualTo(1L);
        } finally {
            PostgresSupport.dropSchema(SCHEMA);
        }
    }
}
package ru.itmo.is.m4;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 / NFR-11, PLAYBOOK §9/M4 (M-06), Module M4.
 *
 * <p>Число SQL-запросов на страницу {@code GET /inventory} не должно зависеть от {@code size}:
 * ожидается content + count + inventorytype + instock + pricing + rentalspot (6) и 1 запрос
 * {@code JwtFilter} ({@code UserDirectory.exists}). Счётчик — Hibernate statistics
 * ({@code generate_statistics: true} в application-test.yaml).
 */
class InventoryQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers AC-CROSS-7: size=5 и size=20 дают одинаковое число запросов.
    @Test
    void queryCountDoesNotGrowWithPageSize() {
        // 6 предметов фикстуры + 15 добавленных: size=20 должен быть содержательным
        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 1, 165.0 + n, 'available', 'good', 0.0 FROM generate_series(1, 15) n");
        jdbc().update("INSERT INTO instock (spotid, inventoryid) "
                + "SELECT 1, id FROM inventory WHERE id > 6");

        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        // прогрев пула и метаданных, чтобы первая страница не искажала счётчик
        api().withToken(manager).getJson("/inventory?size=5", 200);

        long statementsAtSize5 = statementsFor(manager, 5);
        long statementsAtSize20 = statementsFor(manager, 20);

        assertThat(statementsAtSize20)
                .as("AC-CROSS-7: SQL-запросов при size=5 — %d, при size=20 — %d",
                        statementsAtSize5, statementsAtSize20)
                .isEqualTo(statementsAtSize5);
        assertThat(statementsAtSize5)
                .as("§9/M4 (M-06): 6 запросов страницы + 1 запрос JwtFilter (UserDirectory.exists)")
                .isLessThanOrEqualTo(7L);
    }

    private long statementsFor(String accessToken, int size) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/inventory?size=" + size + "&sort=id,asc", 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.maps("$.content"))
                .as("страница size=%d должна быть заполнена", size)
                .hasSize(size);
        return after - before;
    }
}
package ru.itmo.is.m6;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 для {@code GET /repair-requests}, PLAYBOOK §2.3 / §9 M6, Module M6.
 */
class RepairQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers AC-CROSS-7: число SQL не зависит от size.
    @Test
    void queryCountDoesNotGrowWithPageSize() {
        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 2, 230.0 + n, 'needs_repair', 'damaged', 0.0 FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO instock (spotid, inventoryid) SELECT 1, id FROM inventory WHERE id > 6");
        jdbc().update("INSERT INTO repairrequest (repaircenterid, inventoryid, price, status, description, createdat) "
                + "SELECT 1, id, 0.0, 'pending', 'Массовая заявка', LOCALTIMESTAMP - INTERVAL '1 hour' "
                + "FROM inventory WHERE id > 6");

        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).getJson("/repair-requests?size=5", 200);

        long statementsAtSize5 = statementsFor(manager, 5);
        long statementsAtSize20 = statementsFor(manager, 20);

        assertThat(statementsAtSize20)
                .as("AC-CROSS-7: SQL при size=5 — %d, при size=20 — %d",
                        statementsAtSize5, statementsAtSize20)
                .isEqualTo(statementsAtSize5);
        assertThat(statementsAtSize5)
                .as("страница + count + пакетные подгрузки (типы/размещения/ремонтные пункты) + JwtFilter")
                .isLessThanOrEqualTo(12L);
    }

    private long statementsFor(String accessToken, int size) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/repair-requests?size=" + size, 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.maps("$.content")).as("странице size=%d заполнена", size).hasSize(size);
        return after - before;
    }
}
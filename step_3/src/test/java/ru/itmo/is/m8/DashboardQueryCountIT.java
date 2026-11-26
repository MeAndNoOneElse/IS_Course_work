package ru.itmo.is.m8;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 для {@code GET /analytics/dashboard}, PLAYBOOK §2.3 / §9 M8, Module M8.
 *
 * <p>Дашборд считается агрегатными запросами: число SQL не должно расти с числом строк
 * {@code purchase}/{@code transfer}.
 */
class DashboardQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers AC-CROSS-7: постоянное число запросов независимо от объёма данных.
    @Test
    void dashboardQueryCountDoesNotGrowWithRows() {
        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).getJson("/analytics/dashboard", 200);

        long statementsOnSmallData = statementsFor(manager);

        jdbc().update("INSERT INTO purchase (inventoryid, typeid, price, source, date) "
                + "SELECT NULL, 1, 100.0 + n, 'Bulk', CURRENT_DATE FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO transfer (senderspotid, recipientspotid, price, status) "
                + "SELECT 1, 2, 100.0 + n, 'created' FROM generate_series(1, 20) n");

        long statementsOnLargeData = statementsFor(manager);

        assertThat(statementsOnLargeData)
                .as("AC-CROSS-7: на малых данных — %d запросов, на больших — %d",
                        statementsOnSmallData, statementsOnLargeData)
                .isEqualTo(statementsOnSmallData);
        assertThat(statementsOnSmallData)
                .as("агрегаты (revenue/expenses/счётчики) + JwtFilter, без N+1")
                .isLessThanOrEqualTo(25L);
    }

    private long statementsFor(String accessToken) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/analytics/dashboard", 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.value("$.profit")).isNotNull();
        return after - before;
    }
}
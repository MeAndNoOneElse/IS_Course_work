package ru.itmo.is.m16;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 / PLAYBOOK §21.3 (P2-12) для M16, Module M16.
 *
 * <p>Полный HTTP: {@code JwtFilter} входит, логин — нет. Refresh =
 * {@code JwtFilter + DbClock + delete + demandHistory + N вставок}; recommendation ≤ 6
 * ({@code JwtFilter + 5 сервисных}).
 */
class AnalyticsP2QueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers §21.3: refresh укладывается в бюджет (1 строка истории → 1 вставка).
    @Test
    void forecastRefreshRespectsBudget() {
        jdbc().update("INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat) "
                + "SELECT 1, 2, 1, 1, INTERVAL '1 hour', 'active', "
                + "(CURRENT_DATE + 1) - INTERVAL '28 days' FROM generate_series(1, 4)");

        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).post("/analytics/forecast/refresh", null, 204);

        Statistics statistics = statistics();
        long before = statistics.getPrepareStatementCount();
        api().withToken(manager).post("/analytics/forecast/refresh", null, 204);
        long statements = statistics.getPrepareStatementCount() - before;

        assertThat(statements)
                .as("JwtFilter + DbClock + delete + demandHistory + 1 insert")
                .isLessThanOrEqualTo(6L);
    }

    // Covers §21.3: recommendation ≤6 (JwtFilter + 5 сервисных) и не растёт с числом предметов.
    @Test
    void pricingRecommendationRespectsBudget() {
        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        String path = "/analytics/pricing-recommendation?spotId=1&typeId=1&size=160";
        api().withToken(manager).getJson(path, 200);

        long statementsBefore = statementsFor(manager, path);
        assertThat(statementsBefore)
                .as("JwtFilter + 5 сервисных (spot/priceStats/competitorAvg/inventoryReport/sumForecast)")
                .isLessThanOrEqualTo(6L);

        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 1, 160.0, 'available', 'good', 0.0 FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO instock (spotid, inventoryid) SELECT 1, id FROM inventory WHERE id > 6");
        jdbc().update("INSERT INTO pricing (inventoryid, spotid, price) "
                + "SELECT id, 1, 1500.0 FROM inventory WHERE id > 6");

        assertThat(statementsFor(manager, path))
                .as("recommendation не делает N+1").isEqualTo(statementsBefore);
    }

    private long statementsFor(String accessToken, String path) {
        Statistics statistics = statistics();
        long before = statistics.getPrepareStatementCount();
        api().withToken(accessToken).getJson(path, 200);
        long after = statistics.getPrepareStatementCount();
        return after - before;
    }

    private Statistics statistics() {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);
        return statistics;
    }
}
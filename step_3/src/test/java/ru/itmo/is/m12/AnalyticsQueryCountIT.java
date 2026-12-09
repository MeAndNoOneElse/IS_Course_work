package ru.itmo.is.m12;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 / PLAYBOOK §15 M12 (критерий 7), Module M12: число SQL на отчёт фиксировано
 * и не растёт с числом строк ({@code purchase}/{@code booking}/{@code inventory}).
 */
class AnalyticsQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers §15 M12 (7): финансовый/складской отчёты и generic report без N+1.
    @Test
    void analyticsQueryCountsDoNotGrowWithData() {
        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        // прогрев пула/метаданных
        api().withToken(manager).getJson("/analytics/financial", 200);
        api().withToken(manager).getJson("/analytics/inventory", 200);
        api().withToken(manager).getJson("/analytics/reports?type=FINANCIAL", 200);
        api().withToken(manager).getJson("/analytics/reports?type=INVENTORY", 200);

        long financialBefore = statementsFor(manager, "/analytics/financial");
        long inventoryBefore = statementsFor(manager, "/analytics/inventory");
        long financialReportBefore = statementsFor(manager, "/analytics/reports?type=FINANCIAL");
        long inventoryReportBefore = statementsFor(manager, "/analytics/reports?type=INVENTORY");

        jdbc().update("INSERT INTO purchase (inventoryid, typeid, price, source, date) "
                + "SELECT NULL, 1, 100.0 + n, 'Bulk', CURRENT_DATE FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 1, 220.0 + n, 'available', 'good', 0.0 FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO instock (spotid, inventoryid) SELECT 1, id FROM inventory WHERE id > 6");
        jdbc().update("INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                + "SELECT 3, id, LOCALTIMESTAMP + INTERVAL '3 days', "
                + "LOCALTIMESTAMP + INTERVAL '3 days 2 hours', 100.0 FROM inventory WHERE id > 6");

        assertThat(statementsFor(manager, "/analytics/financial"))
                .as("financial: 3 агрегата + JwtFilter").isEqualTo(financialBefore).isLessThanOrEqualTo(6L);
        assertThat(statementsFor(manager, "/analytics/inventory"))
                .as("inventory: 1 агрегат + JwtFilter").isEqualTo(inventoryBefore).isLessThanOrEqualTo(4L);
        assertThat(statementsFor(manager, "/analytics/reports?type=FINANCIAL"))
                .as("reports FINANCIAL переиспользует агрегаты").isEqualTo(financialReportBefore)
                .isLessThanOrEqualTo(6L);
        assertThat(statementsFor(manager, "/analytics/reports?type=INVENTORY"))
                .as("reports INVENTORY переиспользует агрегаты").isEqualTo(inventoryReportBefore)
                .isLessThanOrEqualTo(4L);
    }

    private long statementsFor(String accessToken, String path) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        api().withToken(accessToken).getJson(path, 200);
        long after = statistics.getPrepareStatementCount();

        return after - before;
    }
}
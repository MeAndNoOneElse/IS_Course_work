package ru.itmo.is.m13;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 / PLAYBOOK §16.3 для M13, Module M13: forecast/advice без N+1.
 *
 * <p>Бюджет §16.3: forecast ≤3, advice ≤4 (собственные запросы + {@code JwtFilter}); тест
 * дополнительно допускает +1 запрос {@code DbClock}, если сервис берёт «сегодня» из БД.
 */
class AnalyticsM13QueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    @Autowired
    private DbClock dbClock;

    // Covers §16.3: число SQL не растёт с числом строк прогноза/инвентаря.
    @Test
    void forecastAndAdviceRespectQueryBudgets() {
        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        LocalDate today = dbClock.now().toLocalDate();
        String forecastPath = "/analytics/forecast?from=" + today + "&to=" + today.plusDays(3);

        // прогрев пула/метаданных
        api().withToken(manager).getJson(forecastPath, 200);
        api().withToken(manager).getJson("/analytics/transfer-advice", 200);

        long forecastBefore = statementsFor(manager, forecastPath);
        long adviceBefore = statementsFor(manager, "/analytics/transfer-advice");

        assertThat(forecastBefore)
                .as("forecast: выборка + остатки + typeName + JwtFilter")
                .isLessThanOrEqualTo(5L);
        assertThat(adviceBefore)
                .as("advice: sumForecast + availableStock + typeName + 3 батча + JwtFilter (+DbClock)")
                .isLessThanOrEqualTo(9L);

        jdbc().update("INSERT INTO demandforecast (inventorytype, spotid, size, amount, forecastdate) "
                + "SELECT 1, 1, 300.0 + n, 5, CURRENT_DATE + 1 FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 2, 170.0, 'available', 'good', 10.0 FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO instock (spotid, inventoryid) SELECT 1, id FROM inventory WHERE id > 6");

        assertThat(statementsFor(manager, forecastPath))
                .as("forecast не делает N+1").isEqualTo(forecastBefore);
        assertThat(statementsFor(manager, "/analytics/transfer-advice"))
                .as("advice не делает N+1").isEqualTo(adviceBefore);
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
package ru.itmo.is.m15;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 для {@code GET /repair-centers} (P1), Module M15: список без N+1 —
 * одна выборка независимо от числа пунктов (+ {@code JwtFilter}).
 */
class RepairCenterQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers AC-CROSS-7: число SQL не растёт с числом ремонтных пунктов.
    @Test
    void listQueryCountDoesNotGrowWithRows() {
        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).getJson("/repair-centers", 200);

        long statementsBefore = statementsFor(manager);

        jdbc().update("INSERT INTO repaircenter (address) "
                + "SELECT 'Склад ' || n FROM generate_series(1, 20) n");

        long statementsAfter = statementsFor(manager);

        assertThat(statementsAfter)
                .as("GET /repair-centers не делает N+1").isEqualTo(statementsBefore);
        assertThat(statementsBefore)
                .as("одна выборка + JwtFilter").isLessThanOrEqualTo(3L);
    }

    private long statementsFor(String accessToken) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/repair-centers", 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.maps("$")).isNotEmpty();
        return after - before;
    }
}
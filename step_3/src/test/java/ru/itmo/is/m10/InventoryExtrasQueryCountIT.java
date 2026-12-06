package ru.itmo.is.m10;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §15 M10 (критерий 6) / §16.3, P1-03: бюджеты SQL для inventory extras.
 *
 * <p>Бюджет относится к запросам самого endpoint'а (history ≤6, attention ≤5,
 * recommendation ≤6); в измерение добавляется 1 запрос {@code JwtFilter}
 * ({@code UserDirectory.exists}).
 */
class InventoryExtrasQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers P1-03: фиксированное число запросов на каждый extras-endpoint.
    @Test
    void extrasRespectQueryBudgets() {
        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);

        // прогрев пула/метаданных
        api().withToken(manager).getJson("/inventory/4/history", 200);
        api().withToken(manager).getJson("/inventory/attention", 200);
        api().withToken(manager).getJson("/inventory/5/repair-recommendation", 200);

        long history = statementsFor(manager, "/inventory/4/history");
        long attention = statementsFor(manager, "/inventory/attention");
        long recommendation = statementsFor(manager, "/inventory/5/repair-recommendation");

        assertThat(history)
                .as("history: 1 (404-check) + 1 (placement header) + 4 выборки = 6, плюс JwtFilter")
                .isLessThanOrEqualTo(7L);
        assertThat(attention)
                .as("attention: критерии + пакетные typeName/адреса ≤5, плюс JwtFilter")
                .isLessThanOrEqualTo(6L);
        assertThat(recommendation)
                .as("recommendation: ≤6 запросов, плюс JwtFilter")
                .isLessThanOrEqualTo(7L);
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
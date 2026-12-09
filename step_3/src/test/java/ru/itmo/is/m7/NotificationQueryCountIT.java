package ru.itmo.is.m7;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 для {@code GET /notifications}, PLAYBOOK §2.3 / §9 M7, Module M7.
 */
class NotificationQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers AC-CROSS-7: число SQL не зависит от size (native join + count).
    @Test
    void queryCountDoesNotGrowWithPageSize() {
        jdbc().update("INSERT INTO notification (message, createdat) "
                + "SELECT 'Массовое уведомление ' || n, LOCALTIMESTAMP - (n || ' minutes')::interval "
                + "FROM generate_series(1, 20) n");
        jdbc().update("INSERT INTO addressto (employeeid, notificationid, isread, readat) "
                + "SELECT 2, id, FALSE, NULL FROM notification WHERE id > 1");

        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).getJson("/notifications?size=5", 200);

        long statementsAtSize5 = statementsFor(manager, 5);
        long statementsAtSize20 = statementsFor(manager, 20);

        assertThat(statementsAtSize20)
                .as("AC-CROSS-7: SQL при size=5 — %d, при size=20 — %d",
                        statementsAtSize5, statementsAtSize20)
                .isEqualTo(statementsAtSize5);
        assertThat(statementsAtSize5)
                .as("страница + count + JwtFilter")
                .isLessThanOrEqualTo(10L);
    }

    private long statementsFor(String accessToken, int size) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/notifications?size=" + size, 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.maps("$.content")).as("страница size=%d заполнена", size).hasSize(size);
        return after - before;
    }
}
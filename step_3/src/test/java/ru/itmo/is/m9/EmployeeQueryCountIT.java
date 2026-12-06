package ru.itmo.is.m9;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §14.3 (D-P1-06) / §15 M9 (критерий 9): страница сотрудников — 3 SQL
 * (content + count + spots) независимо от {@code size}, плюс 1 запрос {@code JwtFilter}.
 */
class EmployeeQueryCountIT extends AbstractIntegrationTest {

    private static final String BCRYPT =
            "$2b$10$qNv31XzN47Xqsq3KXR3K6.JMnwmJfT2oopFjfJ8BkrY662QthtNnK";

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers §15 M9 (критерий 9): нет N+1 и пакетная подгрузка spotAddress.
    @Test
    void employeePageQueryCountDoesNotGrowWithSize() {
        jdbc().update("INSERT INTO employee (name, position, rentalspot, email, passwordhash) "
                + "SELECT 'Сотрудник ' || n, 'cashier', 1, 'bulk' || n || '@example.com', ? "
                + "FROM generate_series(1, 18) n", BCRYPT);

        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).getJson("/employees?size=5", 200);

        long statementsAtSize5 = statementsFor(manager, 5);
        long statementsAtSize20 = statementsFor(manager, 20);

        assertThat(statementsAtSize20)
                .as("SQL при size=5 — %d, при size=20 — %d", statementsAtSize5, statementsAtSize20)
                .isEqualTo(statementsAtSize5);
        assertThat(statementsAtSize5)
                .as("content + count + spots (3) + JwtFilter (1)")
                .isLessThanOrEqualTo(4L);
    }

    private long statementsFor(String accessToken, int size) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/employees?size=" + size, 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.maps("$.content")).as("страница size=%d заполнена", size).hasSize(size);
        return after - before;
    }
}
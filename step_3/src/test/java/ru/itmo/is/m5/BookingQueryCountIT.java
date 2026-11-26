package ru.itmo.is.m5;

import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-7 для {@code GET /bookings}, PLAYBOOK §2.3 / §9 M5, Module M5.
 *
 * <p>Число SQL-запросов на страницу не должно зависеть от {@code size}: связи подгружаются
 * пакетно ({@code findAllByIdIn}), а не по одной строке.
 */
class BookingQueryCountIT extends AbstractIntegrationTest {

    @Autowired
    private EntityManagerFactory entityManagerFactory;

    // Covers AC-CROSS-7: size=5 и size=20 дают одинаковое число запросов.
    @Test
    void queryCountDoesNotGrowWithPageSize() {
        prepareBookings();

        String manager = api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
        api().withToken(manager).getJson("/bookings?size=5", 200);

        long statementsAtSize5 = statementsFor(manager, 5);
        long statementsAtSize20 = statementsFor(manager, 20);

        assertThat(statementsAtSize20)
                .as("AC-CROSS-7: SQL при size=5 — %d, при size=20 — %d",
                        statementsAtSize5, statementsAtSize20)
                .isEqualTo(statementsAtSize5);
        assertThat(statementsAtSize5)
                .as("страница + count + пакетные подгрузки (клиенты/типы/размещения/точки) + JwtFilter")
                .isLessThanOrEqualTo(10L);
    }

    private void prepareBookings() {
        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 1, 200.0 + n, 'available', 'good', 0.0 FROM generate_series(1, 18) n");
        jdbc().update("INSERT INTO instock (spotid, inventoryid) SELECT 1, id FROM inventory WHERE id > 6");
        jdbc().update("INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                + "SELECT 3, id, LOCALTIMESTAMP + INTERVAL '3 days', "
                + "LOCALTIMESTAMP + INTERVAL '3 days 2 hours', 1000.0 FROM inventory WHERE id > 6");
    }

    private long statementsFor(String accessToken, int size) {
        Statistics statistics = entityManagerFactory.unwrap(SessionFactory.class).getStatistics();
        statistics.setStatisticsEnabled(true);

        long before = statistics.getPrepareStatementCount();
        var body = api().withToken(accessToken).getJson("/bookings?size=" + size, 200);
        long after = statistics.getPrepareStatementCount();

        assertThat(body.maps("$.content")).as("страница size=%d заполнена", size).hasSize(size);
        return after - before;
    }
}
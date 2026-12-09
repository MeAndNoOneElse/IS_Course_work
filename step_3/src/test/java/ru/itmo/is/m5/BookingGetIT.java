package ru.itmo.is.m5;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-BKG-3, AC-BKG-4, OI-7, Module M5 (PLAYBOOK §8.2, §8.4, §9/M5).
 */
class BookingGetIT extends AbstractIntegrationTest {

    // Covers FR-BKG-3 / §8.4: клиент читает свою бронь.
    @Test
    void clientReadsOwnBooking() {
        JsonBody booking = api().withToken(client()).getJson("/bookings/2", 200);

        assertThat(booking.longValue("$.id")).isEqualTo(2L);
        assertThat(booking.longValue("$.clientId")).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(booking.text("$.clientName")).isEqualTo("Демо Клиент");
        assertThat(booking.longValue("$.inventoryId")).isEqualTo(3L);
        assertThat(booking.text("$.typeName")).isEqualTo("Лыжи горные");
        assertThat(booking.doubleValue("$.size")).isEqualTo(170.0);
        assertThat(booking.longValue("$.spotId")).isEqualTo(2L);
        assertThat(booking.text("$.spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(LocalDateTime.parse(booking.text("$.start"))).isNotNull();
        assertThat(LocalDateTime.parse(booking.text("$.end"))).isNotNull();
        assertThat(booking.doubleValue("$.price")).isEqualTo(2000.0);
        assertThat(booking.raw()).containsPattern("\"price\"\\s*:\\s*2000\\.00(?![0-9])");
        assertThat(booking.text("$.status")).isEqualTo("UPCOMING");
    }

    // Covers AC-BKG-4: чужая бронь под клиентом → 403 FORBIDDEN.
    @Test
    void clientCannotReadForeignBooking() {
        ProblemAssertions.problem(api().withToken(client()).get("/bookings/1", 403), 403, "FORBIDDEN");
    }

    // Covers FR-BKG-3: сотрудник читает бронь предмета своей точки (через InStock).
    @Test
    void employeeReadsBookingOnOwnSpot() {
        JsonBody booking = api().withToken(cashier()).getJson("/bookings/1", 200);

        assertThat(booking.longValue("$.id")).isEqualTo(1L);
        assertThat(booking.longValue("$.spotId")).isEqualTo(1L);
        assertThat(booking.text("$.clientName")).isEqualTo("Анна Смирнова");
    }

    // Covers FR-BKG-3: бронь предмета другой точки → 403.
    @Test
    void employeeCannotReadForeignSpotBooking() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/bookings/2", 403), 403, "FORBIDDEN");
    }

    // Covers FR-BKG-3 / A-1: менеджер не ограничен точкой.
    @Test
    void managerReadsAnyBooking() {
        assertThat(api().withToken(manager()).getJson("/bookings/2", 200).longValue("$.id")).isEqualTo(2L);
        assertThat(api().withToken(manager()).getJson("/bookings/1", 200).longValue("$.id")).isEqualTo(1L);
    }

    // Covers FR-BKG-3: несуществующая бронь → 404 NOT_FOUND.
    @Test
    void unknownBookingIsNotFound() {
        var response = api().withToken(manager()).get("/bookings/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/bookings/999999");
    }

    // Covers OI-7: предмет без InStock → EMPLOYEE 403 (fail-closed), MANAGER 200 с null-полями.
    @Test
    void bookingForItemWithoutPlacement() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 195.0, 'available', 'good', 0.0) RETURNING id", Long.class);
        long bookingId = jdbc().queryForObject(
                "INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                        + "VALUES (?, ?, LOCALTIMESTAMP + INTERVAL '2 days', "
                        + "LOCALTIMESTAMP + INTERVAL '2 days 4 hours', 1000.0) RETURNING id",
                Long.class, TestTokens.CLIENT_ID, inventoryId);

        ProblemAssertions.problem(api().withToken(cashier()).get("/bookings/" + bookingId, 403),
                403, "FORBIDDEN");

        JsonBody managerView = api().withToken(manager()).getJson("/bookings/" + bookingId, 200);
        assertThat(managerView.longValue("$.inventoryId")).isEqualTo(inventoryId);
        assertThat(managerView.value("$.spotId")).as("OI-7: нет InStock → spotId = null").isNull();
        assertThat(managerView.value("$.spotAddress")).isNull();
        assertThat(managerView.raw()).contains("\"spotId\":null");
        assertThat(managerView.text("$.typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(managerView.doubleValue("$.price")).isEqualTo(1000.0);

        JsonBody clientView = api().withToken(client()).getJson("/bookings/" + bookingId, 200);
        assertThat(clientView.value("$.spotId")).isNull();
    }

    // Covers §6.1: карточка брони требует аутентификации.
    @Test
    void readingRequiresAuthentication() {
        ProblemAssertions.problem(api().get("/bookings/1", 401), 401, "UNAUTHORIZED");
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
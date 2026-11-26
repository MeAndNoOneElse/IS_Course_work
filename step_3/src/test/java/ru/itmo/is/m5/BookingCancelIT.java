package ru.itmo.is.m5;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-BKG-4, AC-BKG-3, AC-BKG-5, Module M5 (PLAYBOOK §8.2, §9/M5, §6.3 п.1).
 *
 * <p>После удаления брони выполняется компенсация №1: {@code Inventory.State} пересчитывается
 * в той же транзакции (триггеры этапа 2 DELETE не обрабатывают).
 */
class BookingCancelIT extends AbstractIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private DbClock dbClock;

    // Covers AC-BKG-3: отмена единственной будущей брони освобождает предмет.
    @Test
    void cancelOwnFutureBookingReleasesInventory() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        long bookingId = createBooking(5L, start, start.plusHours(4));
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("booked");

        api().withToken(client()).delete("/bookings/" + bookingId, 204);

        assertThat(count("SELECT COUNT(*) FROM booking WHERE id = ?", bookingId)).isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("AC-BKG-3 / компенсация №1: будущих броней нет → available")
                .isEqualTo("available");
    }

    // Covers AC-BKG-3: при наличии другой будущей брони состояние остаётся booked.
    @Test
    void cancelKeepsBookedWhileAnotherFutureBookingExists() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        long first = createBooking(5L, start, start.plusHours(4));
        long second = createBooking(5L, start.plusDays(2), start.plusDays(2).plusHours(4));

        api().withToken(client()).delete("/bookings/" + first, 204);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("осталась будущая бронь → booked")
                .isEqualTo("booked");

        api().withToken(client()).delete("/bookings/" + second, 204);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("available");
    }

    // Covers AC-BKG-5: отмена начавшейся брони → 409 BOOKING_CONFLICT.
    @Test
    void cancelStartedBookingIsConflict() {
        LocalDateTime now = seconds(dbClock.now());
        long bookingId = createBooking(5L, now.minusHours(1), now.plusHours(3));

        ProblemAssertions.problem(api().withToken(client()).delete("/bookings/" + bookingId, 409),
                409, "BOOKING_CONFLICT");

        assertThat(count("SELECT COUNT(*) FROM booking WHERE id = ?", bookingId))
                .as("бронь не удалена")
                .isEqualTo(1L);
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("booked");
    }

    // Covers FR-BKG-4: чужая бронь → 403 FORBIDDEN.
    @Test
    void cancelForeignBookingIsForbidden() {
        ProblemAssertions.problem(api().withToken(client()).delete("/bookings/1", 403), 403, "FORBIDDEN");

        assertThat(count("SELECT COUNT(*) FROM booking WHERE id = 1")).isEqualTo(1L);
    }

    // Covers FR-BKG-4: несуществующая бронь → 404 NOT_FOUND.
    @Test
    void cancelUnknownBookingIsNotFound() {
        ProblemAssertions.problem(api().withToken(client()).delete("/bookings/999999", 404), 404, "NOT_FOUND");
    }

    // Covers FR-BKG-4: сотрудник отменяет бронь на своей точке; чужая точка → 403.
    @Test
    void employeeCancelsBookingOnOwnSpotOnly() {
        String cashier = cashier();

        ProblemAssertions.problem(api().withToken(cashier).delete("/bookings/2", 403), 403, "FORBIDDEN");

        api().withToken(cashier).delete("/bookings/1", 204);

        assertThat(count("SELECT COUNT(*) FROM booking WHERE id = 1")).isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 2"))
                .as("inventory 2 был booked, будущих броней нет → available")
                .isEqualTo("available");
    }

    // Covers §6.3 п.1: состояние rented не перезаписывается компенсацией.
    @Test
    void cancelDoesNotReleaseRentedInventory() {
        long bookingId = jdbc().queryForObject(
                "INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                        + "VALUES (?, 1, LOCALTIMESTAMP + INTERVAL '10 days', "
                        + "LOCALTIMESTAMP + INTERVAL '10 days 4 hours', 1000.0) RETURNING id",
                Long.class, TestTokens.CLIENT_ID);

        api().withToken(manager()).delete("/bookings/" + bookingId, 204);

        assertThat(count("SELECT COUNT(*) FROM booking WHERE id = ?", bookingId)).isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = 1"))
                .as("state ∈ {rented} → компенсация не меняет состояние")
                .isEqualTo("rented");
    }

    // Covers §6.1: отмена требует аутентификации.
    @Test
    void cancelRequiresAuthentication() {
        ProblemAssertions.problem(api().delete("/bookings/1", 401), 401, "UNAUTHORIZED");
    }

    private long createBooking(long inventoryId, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryId", inventoryId);
        body.put("start", ISO.format(start));
        body.put("end", ISO.format(end));

        return JsonBody.of(api().withToken(client()).post("/bookings", body, 201)).longValue("$.id");
    }

    private static LocalDateTime seconds(LocalDateTime value) {
        return value.withNano(0);
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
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
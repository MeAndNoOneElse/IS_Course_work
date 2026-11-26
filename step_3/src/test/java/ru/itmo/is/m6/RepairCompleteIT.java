package ru.itmo.is.m6;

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
 * Covers FR-REP-4, AC-REP-4, Module M6 (PLAYBOOK §8.2 Repairs, §9/M6).
 *
 * <p>{@code POST /repair-requests/{id}/complete}: статус {@code completed}, {@code completedAt},
 * {@code Inventory.Condition='good'} и {@code State = booked} при будущей брони, иначе
 * {@code available}.
 */
class RepairCompleteIT extends AbstractIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private DbClock dbClock;

    // Covers AC-REP-4: завершение возвращает предмет в available и condition = good.
    @Test
    void completeReleasesInventory() {
        var response = api().withToken(manager()).post("/repair-requests/1/complete", null, 200);

        JsonBody request = JsonBody.of(response);
        assertThat(request.longValue("$.id")).isEqualTo(1L);
        assertThat(request.text("$.status")).as("AC-CROSS-4").isEqualTo("COMPLETED");
        assertThat(request.text("$.completedAt")).as("AC-REP-4: completedAt заполнен").isNotNull();
        assertThat(LocalDateTime.parse(request.text("$.completedAt"))).isNotNull();

        assertThat(text("SELECT status::text FROM repairrequest WHERE id = 1")).isEqualTo("completed");
        assertThat(jdbc().queryForObject(
                "SELECT completedat IS NOT NULL FROM repairrequest WHERE id = 1", Boolean.class)).isTrue();
        assertThat(text("SELECT condition::text FROM inventory WHERE id = 4"))
                .as("AC-REP-4: condition = good").isEqualTo("good");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 4"))
                .as("будущих броней нет → available").isEqualTo("available");
    }

    // Covers AC-REP-4: при будущей брони предмет возвращается в booked.
    @Test
    void completeKeepsBookedWhenFutureBookingExists() {
        createBooking(5L);
        long requestId = JsonBody.of(api().withToken(cashier()).post("/inventory/5/damage",
                Map.of("description", "Трещина"), 201)).longValue("$.id");

        var response = api().withToken(cashier()).post("/repair-requests/" + requestId + "/complete", null, 200);

        assertThat(JsonBody.of(response).text("$.status")).isEqualTo("COMPLETED");
        assertThat(text("SELECT condition::text FROM inventory WHERE id = 5")).isEqualTo("good");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("AC-REP-4: будущая бронь → booked").isEqualTo("booked");
    }

    // Covers AC-REP-4: повторное завершение → 409 REPAIR_INVALID_STATE.
    @Test
    void repeatedCompleteIsRejected() {
        String manager = manager();
        api().withToken(manager).post("/repair-requests/1/complete", null, 200);

        ProblemAssertions.problem(api().withToken(manager).post("/repair-requests/1/complete", null, 409),
                409, "REPAIR_INVALID_STATE");
    }

    // Covers FR-REP-4: завершение отменённой заявки → 409.
    @Test
    void completeCancelledRequestIsRejected() {
        String manager = manager();
        api().withToken(manager).patch("/repair-requests/1", Map.of("status", "CANCELLED"), 200);

        ProblemAssertions.problem(api().withToken(manager).post("/repair-requests/1/complete", null, 409),
                409, "REPAIR_INVALID_STATE");
    }

    // Covers FR-REP-4: заявка вне своей точки → 403.
    @Test
    void completeOutsideOwnSpotIsForbidden() {
        ProblemAssertions.problem(api().withToken(cashier()).post("/repair-requests/1/complete", null, 403),
                403, "FORBIDDEN");
    }

    // Covers FR-REP-4: несуществующая заявка → 404.
    @Test
    void completeUnknownRequestIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).post("/repair-requests/999999/complete", null, 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: завершение требует аутентификации.
    @Test
    void completeRequiresAuthentication() {
        ProblemAssertions.problem(api().post("/repair-requests/1/complete", null, 401), 401, "UNAUTHORIZED");
    }

    private void createBooking(long inventoryId) {
        LocalDateTime start = dbClock.now().withNano(0).plusDays(2);
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryId", inventoryId);
        body.put("start", ISO.format(start));
        body.put("end", ISO.format(start.plusHours(2)));
        api().withToken(login(TestTokens.CLIENT_EMAIL)).post("/bookings", body, 201);
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }

    private String cashier() {
        return login(TestTokens.CASHIER_EMAIL);
    }

    private String manager() {
        return login(TestTokens.MANAGER_EMAIL);
    }
}
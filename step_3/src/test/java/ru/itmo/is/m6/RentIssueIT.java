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
 * Covers FR-RNT-1, AC-RNT-1…AC-RNT-3, Module M6 (PLAYBOOK §8.2 Rents, §8.3, §9/M6, §5.6).
 *
 * <p>Выдача идёт через pl/pgsql {@code issue_inventory_for_rent}: подходящая бронь клиента
 * удаляется процедурой, состояние инвентаря становится {@code rented}.
 */
class RentIssueIT extends AbstractIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private DbClock dbClock;

    // Covers AC-RNT-1: 201, state ACTIVE, startAt из БД, dueAt = startAt + durationHours.
    @Test
    void cashierIssuesAvailableItem() {
        var response = api().withToken(cashier()).post("/rents", body(TestTokens.CLIENT_ID, 5L, 1L, 4), 201);

        JsonBody rent = JsonBody.of(response);
        assertThat(rent.longValue("$.id")).isPositive();
        assertThat(rent.longValue("$.clientId")).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(rent.text("$.clientName")).isEqualTo("Демо Клиент");
        assertThat(rent.longValue("$.inventoryId")).isEqualTo(5L);
        assertThat(rent.text("$.typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(rent.doubleValue("$.size")).isEqualTo(155.0);
        assertThat(rent.longValue("$.employeeId")).as("employeeId из JWT").isEqualTo(TestTokens.CASHIER_ID);
        assertThat(rent.text("$.employeeName")).isEqualTo("Петр Васильев");
        assertThat(rent.longValue("$.spotId")).isEqualTo(1L);
        assertThat(rent.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(rent.intValue("$.durationHours")).isEqualTo(4);
        assertThat(rent.text("$.state")).as("AC-CROSS-4").isEqualTo("ACTIVE");

        LocalDateTime startAt = LocalDateTime.parse(rent.text("$.startAt"));
        LocalDateTime dueAt = LocalDateTime.parse(rent.text("$.dueAt"));
        assertThat(dueAt).as("dueAt = startAt + duration").isEqualTo(startAt.plusHours(4));
        assertThat(startAt).as("startAt из CURRENT_TIMESTAMP БД").isCloseTo(
                dbClock.now(), org.assertj.core.api.Assertions.within(2, java.time.temporal.ChronoUnit.MINUTES));

        long rentId = rent.longValue("$.id");
        Map<String, Object> row = jdbc().queryForMap(
                "SELECT clientid, inventoryid, employeeid, spotid, state::text AS state, "
                        + "duration = INTERVAL '4 hours' AS four_hours FROM rent WHERE id = ?", rentId);
        assertThat(((Number) row.get("clientid")).longValue()).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(((Number) row.get("inventoryid")).longValue()).isEqualTo(5L);
        assertThat(((Number) row.get("employeeid")).longValue()).isEqualTo(TestTokens.CASHIER_ID);
        assertThat(((Number) row.get("spotid")).longValue()).isEqualTo(1L);
        assertThat(row.get("state")).isEqualTo("active");
        assertThat(row.get("four_hours")).isEqualTo(Boolean.TRUE);

        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("AC-RNT-1: Inventory.State = rented")
                .isEqualTo("rented");
    }

    // Covers AC-RNT-3: подходящая бронь клиента удаляется процедурой.
    @Test
    void matchingClientBookingIsDeleted() {
        LocalDateTime now = seconds(dbClock.now());
        long bookingId = createBookingAsClient(5L, now.plusMinutes(30), now.plusHours(2));

        assertThat(api().withToken(client()).getJson("/bookings/my?size=100", 200).maps("$.content")
                .stream().map(item -> ((Number) item.get("id")).longValue()).toList())
                .as("бронь создана")
                .contains(bookingId);

        api().withToken(cashier()).post("/rents", body(TestTokens.CLIENT_ID, 5L, 1L, 4), 201);

        assertThat(count("SELECT COUNT(*) FROM booking WHERE id = ?", bookingId))
                .as("AC-RNT-3: процедура удаляет подходящую бронь клиента")
                .isZero();
        assertThat(api().withToken(client()).getJson("/bookings/my?size=100", 200).maps("$.content")
                .stream().map(item -> ((Number) item.get("id")).longValue()).toList())
                .doesNotContain(bookingId);
    }

    // Covers FR-RNT-1: чужой spotId для не-менеджера → 403 FORBIDDEN.
    @Test
    void foreignSpotIsForbidden() {
        ProblemAssertions.problem(api().withToken(cashier()).post("/rents",
                body(TestTokens.CLIENT_ID, 5L, 2L, 4), 403), 403, "FORBIDDEN");
    }

    // Covers FR-RNT-1 / §7.3: предмет не на точке выдачи → 409 INVENTORY_NOT_ON_SPOT.
    @Test
    void inventoryOnAnotherSpotIsRejected() {
        ProblemAssertions.problem(api().withToken(cashier()).post("/rents",
                body(TestTokens.ANNA_ID, 3L, 1L, 4), 409), 409, "INVENTORY_NOT_ON_SPOT");
    }

    // Covers FR-RNT-1 / §7.3: повреждённый предмет → 409 INVENTORY_NOT_AVAILABLE.
    @Test
    void damagedInventoryIsRejected() {
        long damaged = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 195.0, 'available', 'damaged', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", damaged);

        ProblemAssertions.problem(api().withToken(cashier()).post("/rents",
                body(TestTokens.CLIENT_ID, damaged, 1L, 4), 409), 409, "INVENTORY_NOT_AVAILABLE");
    }

    // Covers AC-RNT-2 / §7.3: бронь другого клиента на пересекающееся время → 409 BOOKING_CONFLICT.
    @Test
    void otherClientBookingIsConflict() {
        LocalDateTime now = seconds(dbClock.now());
        createBookingAs(TestTokens.ANNA_EMAIL, 5L, now.plusMinutes(30), now.plusHours(2));

        ProblemAssertions.problem(api().withToken(cashier()).post("/rents",
                body(TestTokens.CLIENT_ID, 5L, 1L, 4), 409), 409, "BOOKING_CONFLICT");
    }

    // Covers FR-RNT-1: несуществующий предмет/клиент → 404 NOT_FOUND.
    @Test
    void unknownInventoryOrClientIsNotFound() {
        String cashier = cashier();

        ProblemAssertions.problem(api().withToken(cashier).post("/rents",
                body(TestTokens.CLIENT_ID, 999_999L, 1L, 4), 404), 404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(cashier).post("/rents",
                body(999_999L, 5L, 1L, 4), 404), 404, "NOT_FOUND");
    }

    // Covers FR-RNT-1 / §8.3: durationHours >= 1.
    @Test
    void nonPositiveDurationIsValidationError() {
        ProblemAssertions.validationError(api().withToken(cashier()).post("/rents",
                body(TestTokens.CLIENT_ID, 5L, 1L, 0), 400), "durationHours");
    }

    // Covers A-1/FR-RNT-1: менеджер выдаёт предмет на любой точке.
    @Test
    void managerIssuesOnAnySpot() {
        long item = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (2, 165.0, 'available', 'good', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (2, ?)", item);

        JsonBody rent = JsonBody.of(api().withToken(manager())
                .post("/rents", body(TestTokens.IVAN_ID, item, 2L, 4), 201));

        assertThat(rent.longValue("$.spotId")).isEqualTo(2L);
        assertThat(rent.text("$.spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
        assertThat(rent.text("$.state")).isEqualTo("ACTIVE");
    }

    // Covers §6.1: выдача — только EMPLOYEE.
    @Test
    void issueRequiresEmployeeRole() {
        Map<String, Object> body = body(TestTokens.CLIENT_ID, 5L, 1L, 4);

        ProblemAssertions.problem(api().withToken(client()).post("/rents", body, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/rents", body, 401), 401, "UNAUTHORIZED");
    }

    private Map<String, Object> body(long clientId, long inventoryId, long spotId, int durationHours) {
        Map<String, Object> body = new HashMap<>();
        body.put("clientId", clientId);
        body.put("inventoryId", inventoryId);
        body.put("spotId", spotId);
        body.put("durationHours", durationHours);
        return body;
    }

    private long createBookingAsClient(long inventoryId, LocalDateTime start, LocalDateTime end) {
        return createBooking(api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD), inventoryId, start, end);
    }

    private long createBookingAs(String email, long inventoryId, LocalDateTime start, LocalDateTime end) {
        return createBooking(api().login(email, TestTokens.PASSWORD), inventoryId, start, end);
    }

    private long createBooking(String token, long inventoryId, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryId", inventoryId);
        body.put("start", ISO.format(start));
        body.put("end", ISO.format(end));
        return JsonBody.of(api().withToken(token).post("/bookings", body, 201)).longValue("$.id");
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
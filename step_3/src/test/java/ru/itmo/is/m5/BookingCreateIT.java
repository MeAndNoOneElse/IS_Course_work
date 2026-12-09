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
 * Covers FR-BKG-1, AC-BKG-1, AC-BKG-2, OQ-10, Module M5 (PLAYBOOK §8.2 Bookings, §8.3, §9/M5).
 *
 * <p>Порядок проверок сервиса: {@code end > start} → 404 → состояние/повреждение → пересечение
 * ±20 мин → наличие {@code Pricing} → JPA-вставка (триггер {@code trg_validate_booking}).
 */
class BookingCreateIT extends AbstractIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private DbClock dbClock;

    // Covers AC-BKG-1: 201, status UPCOMING, price суточной ставки, clientId из JWT, state booked.
    @Test
    void clientCreatesBookingForFreeItem() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        LocalDateTime end = start.plusHours(4);

        var response = api().withToken(client()).post("/bookings", body(5L, start, end), 201);

        JsonBody booking = JsonBody.of(response);
        assertThat(booking.longValue("$.id")).isPositive();
        assertThat(booking.longValue("$.clientId")).as("A-3: clientId берётся из JWT")
                .isEqualTo(TestTokens.CLIENT_ID);
        assertThat(booking.text("$.clientName")).isEqualTo("Демо Клиент");
        assertThat(booking.longValue("$.inventoryId")).isEqualTo(5L);
        assertThat(booking.text("$.typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(booking.doubleValue("$.size")).isEqualTo(155.0);
        assertThat(booking.longValue("$.spotId")).isEqualTo(1L);
        assertThat(booking.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(LocalDateTime.parse(booking.text("$.start"))).isEqualTo(start);
        assertThat(LocalDateTime.parse(booking.text("$.end"))).isEqualTo(end);
        assertThat(booking.doubleValue("$.price")).as("1500 * ceil(4ч/24ч) = 1500").isEqualTo(1500.0);
        assertThat(booking.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"price\"\\s*:\\s*1500\\.00(?![0-9])");
        assertThat(booking.text("$.status")).as("AC-CROSS-4").isEqualTo("UPCOMING");

        long bookingId = booking.longValue("$.id");
        Map<String, Object> row = jdbc().queryForMap(
                "SELECT clientid, inventoryid, bookingprice FROM booking WHERE id = ?", bookingId);
        assertThat(((Number) row.get("clientid")).longValue()).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(((Number) row.get("inventoryid")).longValue()).isEqualTo(5L);
        assertThat(((Number) row.get("bookingprice")).doubleValue()).isEqualTo(1500.0);

        assertThat(text("SELECT state::text FROM inventory WHERE id = 5"))
                .as("AC-BKG-1: триггер переводит available → booked")
                .isEqualTo("booked");
    }

    // Covers FR-BKG-1: цена = ставка * ceil(часов/24), минимум 1 сутки.
    @Test
    void priceIsRoundedUpToWholeDaysWithMinimumOneDay() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));

        JsonBody thirtyHours = JsonBody.of(api().withToken(client())
                .post("/bookings", body(5L, start, start.plusHours(30)), 201));
        assertThat(thirtyHours.doubleValue("$.price"))
                .as("30ч → 2 суток → 3000")
                .isEqualTo(3000.0);
        assertThat(thirtyHours.raw()).containsPattern("\"price\"\\s*:\\s*3000\\.00(?![0-9])");

        long secondItem = createAvailableItem(197.0, 1500.0);
        JsonBody twoHours = JsonBody.of(api().withToken(client())
                .post("/bookings", body(secondItem, start.plusDays(3), start.plusDays(3).plusHours(2)), 201));
        assertThat(twoHours.doubleValue("$.price"))
                .as("2ч → минимум 1 сутки → 1500")
                .isEqualTo(1500.0);
    }

    // Covers §8.3 / FR-BKG-1: end <= start → 400 VALIDATION_ERROR (field=end).
    @Test
    void invalidIntervalIsRejected() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));

        ProblemAssertions.validationError(api().withToken(client()).post("/bookings",
                body(5L, start, start), 400), "end");
        ProblemAssertions.validationError(api().withToken(client()).post("/bookings",
                body(5L, start, start.minusHours(1)), 400), "end");

        assertThat(count("SELECT COUNT(*) FROM booking")).isEqualTo(2L);
    }

    // Covers FR-BKG-1: несуществующий предмет → 404 NOT_FOUND.
    @Test
    void unknownInventoryIsNotFound() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));

        var response = api().withToken(client()).post("/bookings",
                body(999_999L, start, start.plusHours(4)), 404);

        ProblemAssertions.problem(response, 404, "NOT_FOUND");
    }

    // Covers AC-BKG-2: damaged/needs_repair/in_repair/written_off → 409 INVENTORY_NOT_AVAILABLE.
    @Test
    void unavailableInventoryIsRejected() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        LocalDateTime end = start.plusHours(4);
        String client = client();

        ProblemAssertions.problem(api().withToken(client).post("/bookings", body(4L, start, end), 409),
                409, "INVENTORY_NOT_AVAILABLE");

        long inRepair = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 195.0, 'in_repair', 'good', 0.0) RETURNING id", Long.class);
        ProblemAssertions.problem(api().withToken(client).post("/bookings", body(inRepair, start, end), 409),
                409, "INVENTORY_NOT_AVAILABLE");

        long writtenOff = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 196.0, 'written_off', 'good', 0.0) RETURNING id", Long.class);
        ProblemAssertions.problem(api().withToken(client).post("/bookings",
                body(writtenOff, start, end), 409), 409, "INVENTORY_NOT_AVAILABLE");

        assertThat(count("SELECT COUNT(*) FROM booking")).isEqualTo(2L);
    }

    // Covers AC-BKG-2 / §5.5.2: пересечение ±20 минут → 409 BOOKING_CONFLICT.
    @Test
    void overlappingBookingIsConflict() {
        LocalDateTime bookingStart = seconds(dbClock.now().plusDays(1));
        String client = client();

        // (a) интервал внутри существующей брони item 2 (now+1d .. +8h)
        ProblemAssertions.problem(api().withToken(client).post("/bookings",
                body(2L, bookingStart.plusHours(7), bookingStart.plusHours(11)), 409),
                409, "BOOKING_CONFLICT");

        // (b) интервал начинается через 10 минут после конца брони — попадает в буфер 20 минут
        ProblemAssertions.problem(api().withToken(client).post("/bookings",
                body(2L, bookingStart.plusHours(8).plusMinutes(10), bookingStart.plusHours(12)), 409),
                409, "BOOKING_CONFLICT");

        // (c) интервал вне буфера — бронь создаётся
        var created = api().withToken(client).post("/bookings",
                body(2L, bookingStart.plusHours(9), bookingStart.plusHours(13)), 201);
        assertThat(JsonBody.of(created).text("$.status")).isEqualTo("UPCOMING");
    }

    // Covers FR-BKG-1 / OQ-10: нет Pricing для (предмет, текущая точка) → 400 (field=inventoryId).
    @Test
    void missingPricingIsValidationError() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        long withoutPricing = createAvailableItem(198.0, null);

        var response = api().withToken(client()).post("/bookings",
                body(withoutPricing, start, start.plusHours(4)), 400);

        ProblemAssertions.validationError(response, "inventoryId");
        assertThat(count("SELECT COUNT(*) FROM booking WHERE inventoryid = ?", withoutPricing)).isZero();
        assertThat(text("SELECT state::text FROM inventory WHERE id = ?", withoutPricing))
                .as("неуспешная бронь не меняет состояние")
                .isEqualTo("available");
    }

    // Covers FR-BKG-1 / §6.1: бронирует только CLIENT.
    @Test
    void bookingRequiresClientRole() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        Map<String, Object> body = body(5L, start, start.plusHours(4));

        ProblemAssertions.problem(api().withToken(cashier()).post("/bookings", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(manager()).post("/bookings", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/bookings", body, 401), 401, "UNAUTHORIZED");
    }

    // Covers FR-BKG-1: вычисляемый status (start <= now < end → ACTIVE, end <= now → FINISHED).
    @Test
    void statusIsComputedFromDatabaseClock() {
        LocalDateTime now = seconds(dbClock.now());
        String client = client();

        JsonBody active = JsonBody.of(api().withToken(client).post("/bookings",
                body(5L, now.minusHours(1), now.plusHours(3)), 201));
        assertThat(active.text("$.status")).as("start <= now < end").isEqualTo("ACTIVE");

        long secondItem = createAvailableItem(199.0, 1500.0);
        JsonBody finished = JsonBody.of(api().withToken(client).post("/bookings",
                body(secondItem, now.minusHours(5), now.minusHours(1)), 201));
        assertThat(finished.text("$.status")).as("end <= now").isEqualTo("FINISHED");

        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("booked");
    }

    private Map<String, Object> body(long inventoryId, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryId", inventoryId);
        body.put("start", ISO.format(start));
        body.put("end", ISO.format(end));
        return body;
    }

    private long createAvailableItem(double size, Double price) {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, ?, 'available', 'good', 0.0) RETURNING id",
                Long.class, (float) size);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inventoryId);
        if (price != null) {
            jdbc().update("INSERT INTO pricing (inventoryid, spotid, price) VALUES (?, 1, ?)",
                    inventoryId, price.floatValue());
        }
        return inventoryId;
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
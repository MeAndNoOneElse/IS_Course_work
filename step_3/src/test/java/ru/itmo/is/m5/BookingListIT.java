package ru.itmo.is.m5;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-BKG-5, AC-BKG-4 (ограничение точки), M-16, Module M5 (PLAYBOOK §8.2, §5.5.2, §9/M5).
 *
 * <p>Фикстура: booking 1 — предмет 2 (точка 1), booking 2 — предмет 3 (точка 2), обе
 * now+1d..+8h. {@code dateFrom}/{@code dateTo} — пересечение интервалов:
 * {@code bookingStart < dateTo+1d} и {@code bookingEnd > dateFrom}.
 */
class BookingListIT extends AbstractIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private DbClock dbClock;

    // Covers FR-BKG-5 / M-16: не-MANAGER видит только брони предметов своей точки.
    @Test
    void cashierSeesOnlyOwnSpotBookings() {
        JsonBody body = api().withToken(cashier()).getJson("/bookings?size=100", 200);

        assertThat(ids(body)).as("booking 2 относится к точке 2").containsExactly(1L);
        assertThat(body.maps("$.content")).allSatisfy(item ->
                assertThat(((Number) item.get("spotId")).longValue()).isEqualTo(1L));
    }

    // Covers FR-BKG-5 / REQ A-2: чужой spotId игнорируется.
    @Test
    void cashierCannotWidenScopeWithSpotId() {
        JsonBody body = api().withToken(cashier()).getJson("/bookings?spotId=2&size=100", 200);

        assertThat(ids(body)).containsExactly(1L);
    }

    // Covers A-1: менеджер видит все брони.
    @Test
    void managerSeesAllBookings() {
        JsonBody body = api().withToken(manager()).getJson("/bookings?size=100", 200);

        assertThat(ids(body)).containsExactlyInAnyOrder(1L, 2L);
        assertThat(body.maps("$.content").stream()
                .map(item -> ((Number) item.get("spotId")).longValue())
                .distinct()
                .toList())
                .containsExactlyInAnyOrder(1L, 2L);
    }

    // Covers FR-BKG-5: фильтры clientId и status (UPPERCASE).
    @Test
    void clientAndStatusFilters() {
        String manager = manager();

        assertThat(ids(list(manager, "clientId=2"))).containsExactly(1L);
        assertThat(ids(list(manager, "clientId=3"))).containsExactly(2L);
        assertThat(ids(list(manager, "clientId=1"))).isEmpty();
        assertThat(ids(list(manager, "status=UPCOMING"))).containsExactlyInAnyOrder(1L, 2L);
        assertThat(ids(list(manager, "clientId=2&status=UPCOMING"))).containsExactly(1L);
        assertThat(ids(list(manager, "clientId=2&status=FINISHED"))).isEmpty();
    }

    // Covers FR-BKG-5 / C-10: dateFrom и dateTo работают независимо (пересечение интервалов).
    @Test
    void dateFromAndDateToFilterByIntersection() {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDateTime start = seconds(dbClock.now().plusDays(10));
        long futureBooking = createBooking(5L, start, start.plusHours(4));

        String manager = manager();
        assertThat(ids(list(manager, "dateFrom=" + today.plusDays(7))))
                .as("только бронь через 10 дней попадает в диапазон [today+7, ∞)")
                .containsExactly(futureBooking);
        assertThat(ids(list(manager, "dateTo=" + today.plusDays(2))))
                .as("брони now+1d попадают, бронь today+10 — нет")
                .containsExactlyInAnyOrder(1L, 2L);
        assertThat(ids(list(manager, "dateFrom=" + today.plusDays(7) + "&dateTo=" + today.plusDays(12))))
                .containsExactly(futureBooking);
        assertThat(ids(list(manager, "dateFrom=" + today.plusDays(20))))
                .isEmpty();
        assertThat(ids(list(manager, "dateTo=" + today)))
                .as("пересечение с сегодняшним днём: брони начинаются завтра")
                .isEmpty();
    }

    // Covers FR-BKG-5: status применяется к вычисленному значению вместе с датами.
    @Test
    void statusAndDateRangeAreCombined() {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDateTime now = seconds(dbClock.now());
        long activeBooking = createBookingOnNewItem(now.minusHours(1), now.plusHours(3));

        String manager = manager();
        assertThat(ids(list(manager, "status=ACTIVE"))).containsExactly(activeBooking);
        assertThat(ids(list(manager, "status=ACTIVE&dateFrom=" + today))).containsExactly(activeBooking);
        assertThat(ids(list(manager, "status=UPCOMING&dateFrom=" + today)))
                .containsExactlyInAnyOrder(1L, 2L);
    }

    // Covers AC-CROSS-2: пагинация списка броней.
    @Test
    void bookingsArePaginated() {
        LocalDateTime start = seconds(dbClock.now().plusDays(10));
        createBooking(5L, start, start.plusHours(4));

        JsonBody page = list(manager(), "size=1&page=0");
        assertThat(page.maps("$.content")).hasSize(1);
        assertThat(((Number) page.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(page.intValue("$.totalPages")).isEqualTo(3);
        assertThat(page.intValue("$.page")).isZero();
        assertThat(page.intValue("$.size")).isEqualTo(1);

        assertThat(list(manager(), "size=1&page=2").maps("$.content")).hasSize(1);
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/bookings?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/bookings?page=-1", 400), "page");
    }

    // Covers FR-BKG-5 / §6.1: список броней — только EMPLOYEE (включая MANAGER).
    @Test
    void listRequiresEmployeeRole() {
        ProblemAssertions.problem(api().withToken(client()).get("/bookings", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/bookings", 401), 401, "UNAUTHORIZED");
    }

    private JsonBody list(String accessToken, String query) {
        return api().withToken(accessToken).getJson("/bookings?" + query, 200);
    }

    private long createBooking(long inventoryId, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryId", inventoryId);
        body.put("start", ISO.format(start));
        body.put("end", ISO.format(end));
        return JsonBody.of(api().withToken(client()).post("/bookings", body, 201)).longValue("$.id");
    }

    private long createBookingOnNewItem(LocalDateTime start, LocalDateTime end) {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 210.0, 'available', 'good', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inventoryId);
        jdbc().update("INSERT INTO pricing (inventoryid, spotid, price) VALUES (?, 1, 1500.0)", inventoryId);
        return createBooking(inventoryId, start, end);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(item -> ((Number) item.get("id")).longValue())
                .toList();
    }

    private static LocalDateTime seconds(LocalDateTime value) {
        return value.withNano(0);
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
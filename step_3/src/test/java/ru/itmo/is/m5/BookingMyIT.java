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
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-BKG-2, AC-BKG-4 (часть), AC-CROSS-2, Module M5 (PLAYBOOK §8.2, §9/M5, §5.5.2).
 */
class BookingMyIT extends AbstractIntegrationTest {

    private static final DateTimeFormatter ISO = DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss");

    @Autowired
    private DbClock dbClock;

    // Covers FR-BKG-2: только брони clientId из JWT (A-3).
    @Test
    void myReturnsOnlyOwnBookings() {
        JsonBody mine = api().withToken(client()).getJson("/bookings/my?size=100", 200);

        assertThat(ids(mine)).as("client 3 владеет только бронью 2").containsExactly(2L);
        assertThat(mine.maps("$.content")).allSatisfy(item ->
                assertThat(((Number) item.get("clientId")).longValue()).isEqualTo(TestTokens.CLIENT_ID));

        JsonBody anna = api().withToken(login(TestTokens.ANNA_EMAIL)).getJson("/bookings/my?size=100", 200);
        assertThat(ids(anna)).as("client 2 владеет бронью 1").containsExactly(1L);
    }

    // Covers FR-BKG-2 / §5.5.2: фильтр по вычисленному status и сортировка start asc, id asc.
    @Test
    void statusFilterUsesComputedValue() {
        LocalDateTime now = seconds(dbClock.now());
        long finishedItem = createAvailableItem(197.0, 1500.0);

        long activeId = createBooking(5L, now.minusHours(1), now.plusHours(3));
        long finishedId = createBooking(finishedItem, now.minusHours(5), now.minusHours(1));

        JsonBody all = api().withToken(client()).getJson("/bookings/my?size=100", 200);
        assertThat(ids(all)).as("сортировка по start asc").containsExactly(finishedId, activeId, 2L);

        assertThat(ids(api().withToken(client()).getJson("/bookings/my?status=UPCOMING&size=100", 200)))
                .containsExactly(2L);
        assertThat(ids(api().withToken(client()).getJson("/bookings/my?status=ACTIVE&size=100", 200)))
                .containsExactly(activeId);
        assertThat(ids(api().withToken(client()).getJson("/bookings/my?status=FINISHED&size=100", 200)))
                .containsExactly(finishedId);
    }

    // Covers AC-CROSS-2 / §8.4: конверт страницы и пагинация «моих» броней.
    @Test
    void myBookingsArePaginated() {
        LocalDateTime now = seconds(dbClock.now());
        long secondItem = createAvailableItem(198.0, 1500.0);
        createBooking(5L, now.plusDays(3), now.plusDays(3).plusHours(4));
        createBooking(secondItem, now.plusDays(5), now.plusDays(5).plusHours(4));

        JsonBody firstPage = api().withToken(client()).getJson("/bookings/my?page=0&size=2", 200);
        assertThat(firstPage.maps("$.content")).hasSize(2);
        assertThat(firstPage.intValue("$.page")).isZero();
        assertThat(firstPage.intValue("$.size")).isEqualTo(2);
        assertThat(((Number) firstPage.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(firstPage.intValue("$.totalPages")).isEqualTo(2);

        JsonBody secondPage = api().withToken(client()).getJson("/bookings/my?page=1&size=2", 200);
        assertThat(secondPage.maps("$.content")).hasSize(1);
        assertThat(secondPage.intValue("$.page")).isEqualTo(1);
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String client = client();

        ProblemAssertions.validationError(api().withToken(client).get("/bookings/my?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(client).get("/bookings/my?page=-1", 400), "page");
    }

    // Covers FR-BKG-2 / §6.1: «мои брони» — только CLIENT.
    @Test
    void myBookingsAreClientOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/bookings/my", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/bookings/my", 401), 401, "UNAUTHORIZED");
    }

    private long createBooking(long inventoryId, LocalDateTime start, LocalDateTime end) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryId", inventoryId);
        body.put("start", ISO.format(start));
        body.put("end", ISO.format(end));

        return JsonBody.of(api().withToken(client()).post("/bookings", body, 201)).longValue("$.id");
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

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(item -> ((Number) item.get("id")).longValue())
                .toList();
    }

    private static LocalDateTime seconds(LocalDateTime value) {
        return value.withNano(0);
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }

    private String client() {
        return login(TestTokens.CLIENT_EMAIL);
    }

    private String cashier() {
        return login(TestTokens.CASHIER_EMAIL);
    }
}
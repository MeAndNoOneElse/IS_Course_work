package ru.itmo.is.m3;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AVL-1, AC-AVL-1…AC-AVL-3, AC-CROSS-4, Module M3 (PLAYBOOK §8.2 Availability,
 * §8.3/§8.4, §9/M3, §6.1).
 *
 * <p>Фикстуры {@code db/reset.sql}: inventory 2 (type 1, size 160, booked, бронь now+1d..+8h),
 * inventory 1 (type 1, size 155, rented), inventory 5 (type 1, size 155, available, Pricing 1500).
 */
class AvailabilityIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");
    private static final DateTimeFormatter ISO = DateTimeFormatter.ISO_LOCAL_DATE_TIME;

    @Autowired
    private DbClock dbClock;

    // Covers FR-AVL-1, AC-AVL-1: свободный предмет на выбранные даты.
    @Test
    void availabilityReturnsFreeItemForInterval() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        LocalDateTime end = start.plusHours(4);

        JsonBody body = availability(1L, 1L, 160f, start, end);

        List<Map<String, Object>> items = body.maps("$");
        assertThat(items).as("AC-AVL-1: ровно один доступный предмет (type 1, size 160)").hasSize(1);

        Map<String, Object> item = items.get(0);
        assertThat(((Number) item.get("inventoryId")).longValue()).isEqualTo(2L);
        assertThat(item.get("condition")).as("AC-CROSS-4: enum в ответе UPPERCASE").isEqualTo("GOOD");
        assertThat(((Number) item.get("wearPercent")).doubleValue())
                .as("wearPercent = Inventory.BookingPercent")
                .isEqualTo(15.0);
        assertThat(((Number) item.get("price")).doubleValue())
                .as("тариф точки 1 (Pricing)")
                .isEqualTo(1500.0);
        assertThat(body.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака после запятой")
                .containsPattern("\"price\"\\s*:\\s*1500\\.00(?![0-9])");

        // Stage-4 fixes #13: выдача содержит имя типа и размер предмета.
        assertThat(item.get("typeName"))
                .as("fixes #13: имя типа предмета в выдаче поиска")
                .isEqualTo("Сноуборд жесткий");
        assertThat(((Number) item.get("size")).doubleValue())
                .as("fixes #13: размер предмета в выдаче поиска")
                .isEqualTo(160.0);
    }

    // Covers AC-AVL-1 / C-01R: предмет в аренде не попадает в выдачу, свободный — попадает.
    @Test
    void availabilityExcludesRentedItemOfSameSize() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));

        JsonBody body = availability(1L, 1L, 155f, start, start.plusHours(4));

        List<Long> ids = body.maps("$").stream()
                .map(item -> ((Number) item.get("inventoryId")).longValue())
                .toList();
        assertThat(ids).as("C-01R: inventory 5 свободен").containsExactly(5L);
        assertThat(ids).as("C-01R: inventory 1 в аренде").doesNotContain(1L);

        Map<String, Object> item = body.maps("$").get(0);
        assertThat(((Number) item.get("wearPercent")).doubleValue()).isEqualTo(5.0);
        assertThat(((Number) item.get("price")).doubleValue()).isEqualTo(1500.0);
    }

    // Covers AC-AVL-2: буфер 20 минут вокруг брони inventory 2.
    @Test
    void bookingOverlapExcludesItem() {
        LocalDateTime bookingStart = seconds(dbClock.now().plusDays(1));

        // (a) интервал внутри брони
        JsonBody inside = availability(1L, 1L, 160f, bookingStart.plusHours(7), bookingStart.plusHours(11));
        assertThat(inside.maps("$")).as("AC-AVL-2: пересечение с бронью → предмет недоступен").isEmpty();

        // (b) интервал заканчивается за 10 минут до начала брони — попадает в буфер ±20 минут
        JsonBody beforeBuffer = availability(1L, 1L, 160f,
                bookingStart.minusMinutes(50), bookingStart.minusMinutes(10));
        assertThat(beforeBuffer.maps("$"))
                .as("AC-AVL-2: буфер 20 минут до начала брони исключает предмет")
                .isEmpty();
    }

    // Covers AC-AVL-3: обязательные параметры → 400 VALIDATION_ERROR.
    @Test
    void missingRequiredParameterIsValidationError() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        String base = "/spots/1/availability?";

        assertValidationError(api().get(base + "size=160&start=" + at(start)
                + "&end=" + at(start.plusHours(4)), 400), "typeId");
        assertValidationError(api().get(base + "typeId=1&start=" + at(start)
                + "&end=" + at(start.plusHours(4)), 400), "size");
        assertValidationError(api().get(base + "typeId=1&size=160&end=" + at(start.plusHours(4)), 400), "start");
        assertValidationError(api().get(base + "typeId=1&size=160&start=" + at(start), 400), "end");
    }

    // Covers AC-AVL-3 / FR-AVL-1: end <= start → 400 VALIDATION_ERROR (field=end).
    @Test
    void endNotAfterStartIsValidationError() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));

        assertValidationError(api().get("/spots/1/availability?typeId=1&size=160&start=" + at(start)
                + "&end=" + at(start), 400), "end");
        assertValidationError(api().get("/spots/1/availability?typeId=1&size=160&start=" + at(start)
                + "&end=" + at(start.minusHours(1)), 400), "end");
    }

    // Covers FR-AVL-1: неизвестная точка/тип/размер → 200 и пустой массив (не 404).
    @Test
    void unknownSpotTypeOrSizeReturnsEmptyArray() {
        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        LocalDateTime end = start.plusHours(4);

        assertThat(availability(999_999L, 1L, 160f, start, end).maps("$"))
                .as("неизвестная точка → []").isEmpty();
        assertThat(availability(1L, 999_999L, 160f, start, end).maps("$"))
                .as("неизвестный тип → []").isEmpty();
        assertThat(availability(1L, 1L, 999f, start, end).maps("$"))
                .as("неизвестный размер → []").isEmpty();
    }

    // Covers FR-AVL-1 / §5.6 (M-04): без Pricing цена — null, а не 0.0.
    @Test
    void priceIsNullWithoutPricing() {
        long inventoryId = jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, 158.0, 'available', 'good', 0.0) RETURNING id", Long.class);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) VALUES (1, ?)", inventoryId);

        LocalDateTime start = seconds(dbClock.now().plusDays(3));
        JsonBody body = availability(1L, 1L, 158f, start, start.plusHours(4));

        List<Map<String, Object>> items = body.maps("$");
        assertThat(items).hasSize(1);
        assertThat(((Number) items.get(0).get("inventoryId")).longValue()).isEqualTo(inventoryId);
        assertThat(items.get(0).get("price")).as("price = null без тарифа").isNull();
        assertThat(((Number) items.get(0).get("wearPercent")).doubleValue()).isEqualTo(0.0);
        assertThat(body.raw()).as("null-поля присутствуют в JSON (REQ §3.1)").contains("\"price\":null");
    }

    private JsonBody availability(long spotId, long typeId, float size,
                                  LocalDateTime start, LocalDateTime end) {
        String path = "/spots/" + spotId + "/availability?typeId=" + typeId
                + "&size=" + size + "&start=" + at(start) + "&end=" + at(end);
        return api().getJson(path, 200);
    }

    private static void assertValidationError(ResponseEntity<String> response, String expectedField) {
        assertThat(response.getStatusCode().value())
                .as("ожидался 400 VALIDATION_ERROR; тело: %s", response.getBody())
                .isEqualTo(400);
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("VALIDATION_ERROR");
        assertThat(body.intValue("$.status")).isEqualTo(400);

        var fields = body.maps("$.errors").stream()
                .map(item -> String.valueOf(item.get("field")))
                .toList();
        assertThat(fields)
                .as("errors[] указывает невалидный параметр")
                .anySatisfy(field -> assertThat(field).containsIgnoringCase(expectedField));
    }

    private static LocalDateTime seconds(LocalDateTime value) {
        return value.withNano(0);
    }

    private static String at(LocalDateTime value) {
        return ISO.format(value);
    }
}
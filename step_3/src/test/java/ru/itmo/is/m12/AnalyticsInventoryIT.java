package ru.itmo.is.m12;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-3, PLAYBOOK §14.8 (Inventory report), §15 M12 (критерий 3), OI-P1-3, Module M12.
 *
 * <p>Счётчики отражают **текущее** состояние {@code Inventory} ({@code from}/{@code to} только
 * валидируются и возвращаются). Группировка {@code (type, size)}, порядок
 * {@code typeName asc, size asc}; {@code booked}/{@code in_transfer}/{@code in_repair} входят
 * в {@code total}, но не в отдельные счётчики.
 */
class AnalyticsInventoryIT extends AbstractIntegrationTest {

    private static final String INVENTORY = "/analytics/inventory";

    @Autowired
    private DbClock dbClock;

    // Covers §14.8: строки по (type, size) на seed-данных.
    @Test
    void inventoryReportReflectsCurrentState() {
        JsonBody body = api().withToken(manager()).getJson(INVENTORY, 200);

        LocalDate today = dbClock.now().toLocalDate();
        assertThat(LocalDate.parse(body.text("$.from"))).isEqualTo(today.withDayOfMonth(1));
        assertThat(LocalDate.parse(body.text("$.to"))).isEqualTo(today);
        assertThat(body.value("$.spotId")).isNull();

        List<Map<String, Object>> rows = body.maps("$.rows");
        assertThat(rows).as("4 пары (type, size)").hasSize(4);
        assertThat(keys(rows))
                .as("typeName asc (Лыжи → Сноуборд), затем size asc")
                .containsExactly("2/170.0", "2/175.0", "1/155.0", "1/160.0");

        Map<String, Object> available = row(rows, 1L, 155.0);
        assertThat(available.keySet()).contains("typeId", "typeName", "size", "total", "rented",
                "available", "needsRepair", "writtenOff", "utilizationPercent");
        assertThat(available.get("typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(number(available, "total")).as("items 1 (rented) и 5 (available)").isEqualTo(2L);
        assertThat(number(available, "rented")).isEqualTo(1L);
        assertThat(number(available, "available")).isEqualTo(1L);
        assertThat(number(available, "needsRepair")).isZero();
        assertThat(number(available, "writtenOff")).isZero();
        assertThat(((Number) available.get("utilizationPercent")).doubleValue()).isEqualTo(50.00);

        Map<String, Object> booked = row(rows, 1L, 160.0);
        assertThat(number(booked, "total")).isEqualTo(1L);
        assertThat(number(booked, "rented")).isZero();
        assertThat(number(booked, "available")).as("booked не считается available").isZero();
        assertThat(((Number) booked.get("utilizationPercent")).doubleValue()).isZero();

        Map<String, Object> mixed = row(rows, 2L, 170.0);
        assertThat(number(mixed, "total")).as("item 3 (booked) + item 6 (rented)").isEqualTo(2L);
        assertThat(number(mixed, "rented")).isEqualTo(1L);
        assertThat(number(mixed, "available")).isZero();

        Map<String, Object> needsRepair = row(rows, 2L, 175.0);
        assertThat(number(needsRepair, "total")).isEqualTo(1L);
        assertThat(number(needsRepair, "needsRepair")).isEqualTo(1L);
        assertThat(number(needsRepair, "available")).isZero();

        assertThat(body.raw())
                .as("REQ §3.1: проценты — ровно 2 знака")
                .containsPattern("\"utilizationPercent\"\\s*:\\s*50\\.00(?![0-9])")
                .containsPattern("\"utilizationPercent\"\\s*:\\s*0\\.00(?![0-9])");
    }

    // Covers OI-P1-3: from/to только валидируются и эхо-возвращаются, счётчики — текущие.
    @Test
    void periodDoesNotChangeCounters() {
        LocalDate today = dbClock.now().toLocalDate();
        String period = "?from=" + today.minusDays(10) + "&to=" + today.minusDays(5);

        JsonBody body = api().withToken(manager()).getJson(INVENTORY + period, 200);

        assertThat(LocalDate.parse(body.text("$.from"))).isEqualTo(today.minusDays(10));
        assertThat(LocalDate.parse(body.text("$.to"))).isEqualTo(today.minusDays(5));
        assertThat(body.maps("$.rows")).as("счётчики не зависят от периода").hasSize(4);
        assertThat(number(row(body.maps("$.rows"), 1L, 155.0), "rented"))
                .as("текущее состояние").isEqualTo(1L);
    }

    // Covers §14.8: фильтры spotId/typeId через текущее размещение.
    @Test
    void filtersNarrowResult() {
        List<Map<String, Object>> spotOne = rows("?spotId=1");
        assertThat(keys(spotOne)).containsExactly("2/170.0", "1/155.0", "1/160.0");
        assertThat(number(row(spotOne, 2L, 170.0), "total"))
                .as("на точке 1 из пары (2,170) только item 6").isEqualTo(1L);
        assertThat(number(row(spotOne, 2L, 170.0), "rented")).isEqualTo(1L);

        List<Map<String, Object>> spotTwo = rows("?spotId=2");
        assertThat(keys(spotTwo)).containsExactly("2/170.0", "2/175.0");
        assertThat(number(row(spotTwo, 2L, 170.0), "total")).isEqualTo(1L);

        assertThat(keys(rows("?typeId=1"))).containsExactly("1/155.0", "1/160.0");
        assertThat(keys(rows("?spotId=2&typeId=2"))).containsExactly("2/170.0", "2/175.0");
        assertThat(rows("?typeId=3")).as("нет предметов типа 3 — пустой результат допустим").isEmpty();
    }

    // Covers §14.8: from > to → 400 VALIDATION_ERROR (field=from).
    @Test
    void invalidPeriodIsRejected() {
        LocalDate today = dbClock.now().toLocalDate();

        var response = api().withToken(manager())
                .get(INVENTORY + "?from=" + today.plusDays(3) + "&to=" + today, 400);

        ProblemAssertions.validationError(response, "from");
    }

    // Covers §6.1 / §14.8: отчёт доступен только MANAGER.
    @Test
    void inventoryReportIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get(INVENTORY, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(INVENTORY, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(INVENTORY, 401), 401, "UNAUTHORIZED");
    }

    private List<Map<String, Object>> rows(String query) {
        return api().withToken(manager()).getJson(INVENTORY + query, 200).maps("$.rows");
    }

    private static Map<String, Object> row(List<Map<String, Object>> rows, long typeId, double size) {
        return rows.stream()
                .filter(row -> ((Number) row.get("typeId")).longValue() == typeId)
                .filter(row -> ((Number) row.get("size")).doubleValue() == size)
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет строки " + typeId + "/" + size));
    }

    private static long number(Map<String, Object> row, String field) {
        return ((Number) row.get(field)).longValue();
    }

    private static List<String> keys(List<Map<String, Object>> rows) {
        return rows.stream()
                .map(row -> ((Number) row.get("typeId")).longValue() + "/"
                        + ((Number) row.get("size")).doubleValue())
                .toList();
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
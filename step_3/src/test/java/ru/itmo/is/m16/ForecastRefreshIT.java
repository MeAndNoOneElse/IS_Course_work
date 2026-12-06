package ru.itmo.is.m16;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-8, PLAYBOOK §19.6.1 (D-P2-04), §20 M16 (критерии 2–3), OI-P2-2, P2-07/P2-14,
 * Module M16.
 *
 * <p>{@code POST /analytics/forecast/refresh}: удаляет {@code forecastdate >= today}, считает
 * историю аренд за 28 дней по {@code ISODOW} и вставляет строки на {@code today+1..+3} с
 * {@code amount = round(rents / 4)} (нули не вставляются). Время — только из БД.
 */
class ForecastRefreshIT extends AbstractIntegrationTest {

    private static final String REFRESH = "/analytics/forecast/refresh";

    // Covers P2-07: 4 аренды (type 1, size 160, spot 1) с тем же ISODOW, что у today+1.
    @Test
    void refreshRebuildsForecastFromRentHistory() {
        insertRentHistory(4, 2L);
        assertThat(count("SELECT COUNT(*) FROM demandforecast"))
                .as("seed: 15 строк прогноза").isEqualTo(15L);

        var response = api().withToken(manager()).post(REFRESH, null, 204);
        assertThat(response.getBody()).as("204 без тела").isNullOrEmpty();

        assertThat(count("SELECT COUNT(*) FROM demandforecast"))
                .as("строки forecastdate >= today удалены и пересчитаны").isEqualTo(1L);

        Map<String, Object> row = jdbc().queryForMap(
                "SELECT inventorytype, spotid, size, amount, forecastdate FROM demandforecast");
        assertThat(((Number) row.get("inventorytype")).longValue()).isEqualTo(1L);
        assertThat(((Number) row.get("spotid")).longValue()).isEqualTo(1L);
        assertThat(((Number) row.get("size")).doubleValue()).isEqualTo(160.0);
        assertThat(((Number) row.get("amount")).intValue())
                .as("round(4 / 4) = 1").isEqualTo(1);
        assertThat(((java.sql.Date) row.get("forecastdate")).toLocalDate())
                .as("forecastDate = today + 1 (из БД)").isEqualTo(tomorrow());

        JsonBody forecast = api().withToken(manager()).getJson("/analytics/forecast", 200);
        List<Map<String, Object>> items = forecast.maps("$");
        assertThat(items).hasSize(1);
        assertThat(((Number) items.get(0).get("amount")).longValue()).isEqualTo(1L);
        assertThat(((Number) items.get(0).get("size")).doubleValue()).isEqualTo(160.0);
        assertThat(items.get(0).get("demandLevel")).as("max = 1 → PEAK").isEqualTo("PEAK");
    }

    // Covers §19.6.1 п.2: при отсутствии истории будущие строки удаляются, новых нет.
    @Test
    void refreshWithoutHistoryClearsFutureForecast() {
        api().withToken(manager()).post(REFRESH, null, 204);

        assertThat(count("SELECT COUNT(*) FROM demandforecast")).isZero();
        assertThat(api().withToken(manager()).getJson("/analytics/forecast", 200).maps("$")).isEmpty();
    }

    // Covers §19.6.1 п.6: идемпотентность — повтор даёт тот же набор строк.
    @Test
    void refreshIsIdempotent() {
        insertRentHistory(4, 2L);

        api().withToken(manager()).post(REFRESH, null, 204);
        Map<String, Object> first = jdbc().queryForMap(
                "SELECT amount, forecastdate FROM demandforecast");

        api().withToken(manager()).post(REFRESH, null, 204);

        assertThat(count("SELECT COUNT(*) FROM demandforecast")).isEqualTo(1L);
        Map<String, Object> second = jdbc().queryForMap(
                "SELECT amount, forecastdate FROM demandforecast");
        assertThat(second.get("amount")).isEqualTo(first.get("amount"));
        assertThat(second.get("forecastdate")).isEqualTo(first.get("forecastdate"));
    }

    // Covers §6.1 / §19.6: пересчёт прогноза — только MANAGER.
    @Test
    void refreshIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).post(REFRESH, null, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).post(REFRESH, null, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().post(REFRESH, null, 401), 401, "UNAUTHORIZED");
    }

    /** 4 аренды предмета {@code inventoryId} с датой {@code (today + 1) - 28 days} (P2-07). */
    private void insertRentHistory(int count, long inventoryId) {
        jdbc().update("INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat) "
                + "SELECT 1, ?, 1, 1, INTERVAL '1 hour', 'active', "
                + "(CURRENT_DATE + 1) - INTERVAL '28 days' FROM generate_series(1, ?)",
                inventoryId, count);
    }

    private LocalDate tomorrow() {
        return jdbc().queryForObject(
                "SELECT (date_trunc('day', LOCALTIMESTAMP) + INTERVAL '1 day')::date", LocalDate.class);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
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
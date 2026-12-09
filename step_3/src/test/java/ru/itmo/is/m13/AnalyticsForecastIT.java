package ru.itmo.is.m13;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-6, PLAYBOOK §14.9 (Forecast), §15 M13 (критерий 3), OI-P1-14, Module M13.
 *
 * <p>Источник — {@code demandforecast} (15 строк из {@code reset.sql}); фильтр
 * {@code forecastdate BETWEEN :from AND :to}, сортировка {@code forecastDate asc, spotId asc,
 * typeId asc, size asc}; {@code demandLevel} — относительно максимума набора:
 * {@code PEAK ≥ 0.8·max}, {@code HIGH ≥ 0.6·max}, {@code MEDIUM ≥ 0.3·max}, иначе {@code LOW}.
 */
class AnalyticsForecastIT extends AbstractIntegrationTest {

    private static final String FORECAST = "/analytics/forecast";

    private static final Comparator<Map<String, Object>> ORDER =
            Comparator.comparing((Map<String, Object> row) ->
                            LocalDate.parse(String.valueOf(row.get("forecastDate"))))
                    .thenComparingLong(row -> ((Number) row.get("spotId")).longValue())
                    .thenComparingLong(row -> ((Number) row.get("typeId")).longValue())
                    .thenComparingDouble(row -> ((Number) row.get("size")).doubleValue());

    @Autowired
    private DbClock dbClock;

    // Covers §14.9: строки forecast, порядок и demandLevel по порогам (максимум = 7).
    @Test
    void forecastReturnsSeedRowsWithDemandLevels() {
        LocalDate today = dbClock.now().toLocalDate();

        List<Map<String, Object>> items = items("");

        assertThat(items).as("15 строк forecast").hasSize(15);
        assertThat(items).isSortedAccordingTo(ORDER);
        assertThat(items.get(0).keySet()).contains("forecastDate", "spotId", "typeId", "typeName",
                "size", "amount", "demandLevel");

        Map<String, Object> first = row(items, today.plusDays(1), 1L, 1L, 155.0);
        assertThat(first.get("typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(((Number) first.get("amount")).longValue()).isEqualTo(5L);
        assertThat(first.get("demandLevel")).as("5 при max=7 → HIGH").isEqualTo("HIGH");

        assertThat(row(items, today.plusDays(2), 1L, 1L, 155.0).get("demandLevel"))
                .as("7 = max → PEAK").isEqualTo("PEAK");
        assertThat(((Number) row(items, today.plusDays(2), 1L, 1L, 155.0).get("amount")).longValue())
                .isEqualTo(7L);
        assertThat(row(items, today.plusDays(1), 1L, 1L, 160.0).get("demandLevel"))
                .as("4 → MEDIUM").isEqualTo("MEDIUM");
        assertThat(row(items, today.plusDays(1), 1L, 2L, 170.0).get("demandLevel"))
                .as("3 → MEDIUM").isEqualTo("MEDIUM");
        assertThat(row(items, today.plusDays(1), 2L, 1L, 155.0).get("demandLevel"))
                .as("2 → LOW").isEqualTo("LOW");
        assertThat(row(items, today.plusDays(1), 2L, 2L, 170.0).get("demandLevel"))
                .as("6 → PEAK").isEqualTo("PEAK");
        assertThat(row(items, today.plusDays(3), 1L, 2L, 170.0).get("demandLevel"))
                .as("2 → LOW").isEqualTo("LOW");

        assertThat(items).allSatisfy(item ->
                assertThat(String.valueOf(item.get("demandLevel")))
                        .as("AC-CROSS-4").isIn("LOW", "MEDIUM", "HIGH", "PEAK"));
        assertThat(items.get(items.size() - 1).get("forecastDate"))
                .isEqualTo(today.plusDays(3).toString());
    }

    // Covers §14.9: явные from/to ограничивают набор; пустой период — [].
    @Test
    void explicitDateRangeFiltersForecast() {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDate dayTwo = today.plusDays(2);

        List<Map<String, Object>> singleDay = items("?from=" + dayTwo + "&to=" + dayTwo);
        assertThat(singleDay).as("5 строк за день +2").hasSize(5);
        assertThat(singleDay).allSatisfy(item ->
                assertThat(item.get("forecastDate")).isEqualTo(dayTwo.toString()));

        assertThat(items("?from=" + today.plusDays(4) + "&to=" + today.plusDays(5)))
                .as("вне данных — пустой массив").isEmpty();
    }

    // Covers §14.9: фильтр spotId.
    @Test
    void spotFilterNarrowsForecast() {
        LocalDate today = dbClock.now().toLocalDate();

        List<Map<String, Object>> spotOne = items("?spotId=1");
        assertThat(spotOne).hasSize(9);
        assertThat(spotOne).allSatisfy(item ->
                assertThat(((Number) item.get("spotId")).longValue()).isEqualTo(1L));

        List<Map<String, Object>> spotTwo = items("?spotId=2");
        assertThat(spotTwo).hasSize(6);
        assertThat(spotTwo).allSatisfy(item ->
                assertThat(((Number) item.get("spotId")).longValue()).isEqualTo(2L));
        assertThat(row(spotTwo, today.plusDays(1), 2L, 2L, 170.0).get("demandLevel"))
                .as("в подмножестве max = 6 → 6 = PEAK").isEqualTo("PEAK");
    }

    // Covers §14.9: from > to → 400 VALIDATION_ERROR (field=from).
    @Test
    void invalidPeriodIsRejected() {
        LocalDate today = dbClock.now().toLocalDate();

        ProblemAssertions.validationError(api().withToken(manager())
                .get(FORECAST + "?from=" + today.plusDays(3) + "&to=" + today.plusDays(1), 400), "from");
    }

    // Covers §6.1 / §14.9: прогноз доступен только MANAGER.
    @Test
    void forecastIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get(FORECAST, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(FORECAST, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(FORECAST, 401), 401, "UNAUTHORIZED");
    }

    private List<Map<String, Object>> items(String query) {
        return api().withToken(manager()).getJson(FORECAST + query, 200).maps("$");
    }

    private static Map<String, Object> row(List<Map<String, Object>> items, LocalDate date,
                                           long spotId, long typeId, double size) {
        return items.stream()
                .filter(item -> LocalDate.parse(String.valueOf(item.get("forecastDate"))).equals(date))
                .filter(item -> ((Number) item.get("spotId")).longValue() == spotId)
                .filter(item -> ((Number) item.get("typeId")).longValue() == typeId)
                .filter(item -> ((Number) item.get("size")).doubleValue() == size)
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет строки forecast " + date + "/" + spotId
                        + "/" + typeId + "/" + size));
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
package ru.itmo.is.m12;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-4, PLAYBOOK §14.8 (Generic report), §15 M12 (критерий 4), Module M12.
 *
 * <p>{@code ReportResponse}: {@code columns[]} = порядок ключей {@code rows[]} и {@code totals};
 * {@code generatedAt} из {@code DbClock}; {@code FINANCIAL} — 3 строки, {@code INVENTORY} —
 * строки по (type, size); неизвестный/отсутствующий {@code type} → 400.
 */
class AnalyticsReportsIT extends AbstractIntegrationTest {

    private static final String REPORTS = "/analytics/reports";

    @Autowired
    private DbClock dbClock;

    // Covers §14.8: FINANCIAL — columns/rows/totals.
    @Test
    void financialReportContainsColumnsRowsAndTotals() {
        LocalDate today = dbClock.now().toLocalDate();
        LocalDate from = today.minusDays(2);
        LocalDate to = today.plusDays(5);

        JsonBody body = api().withToken(manager())
                .getJson(REPORTS + "?type=FINANCIAL&from=" + from + "&to=" + to, 200);

        assertThat(body.text("$.type")).as("AC-CROSS-4").isEqualTo("FINANCIAL");
        assertThat(LocalDate.parse(body.text("$.from"))).isEqualTo(from);
        assertThat(LocalDate.parse(body.text("$.to"))).isEqualTo(to);
        assertThat(body.value("$.spotId")).isNull();
        assertThat(body.text("$.generatedAt")).as("generatedAt заполнен").isNotNull();
        assertThat(LocalDateTime.parse(body.text("$.generatedAt"))).isNotNull();
        assertThat(body.text("$.generatedAt")).doesNotEndWith("Z");

        assertThat(columns(body)).containsExactly("category", "amount");

        List<Map<String, Object>> rows = body.maps("$.rows");
        assertThat(rows).hasSize(3);
        assertThat(rows.stream().map(row -> String.valueOf(row.get("category"))).toList())
                .containsExactly("rent_income", "purchases", "repairs");
        assertThat(rows).allSatisfy(row ->
                assertThat(row.keySet()).containsExactlyInAnyOrder("category", "amount"));
        assertThat(((Number) rows.get(0).get("amount")).doubleValue()).isEqualTo(3500.0);
        assertThat(body.raw())
                .as("ключи rows в порядке columns (LinkedHashMap)")
                .containsPattern("\\{\"category\":\"rent_income\",\"amount\":3500\\.00\\}");

        @SuppressWarnings("unchecked")
        Map<String, Object> totals = (Map<String, Object>) body.value("$.totals");
        assertThat(totals.keySet()).containsExactlyInAnyOrder("income", "expenses", "profit");
        assertThat(((Number) totals.get("income")).doubleValue()).isEqualTo(3500.0);
        assertThat(((Number) totals.get("expenses")).doubleValue()).isZero();
        assertThat(((Number) totals.get("profit")).doubleValue()).isEqualTo(3500.0);
    }

    // Covers §14.8: INVENTORY — 9 колонок, строки по (type, size), totals-агрегаты.
    @Test
    void inventoryReportContainsAllColumnsAndTotals() {
        JsonBody body = api().withToken(manager()).getJson(REPORTS + "?type=INVENTORY", 200);

        assertThat(body.text("$.type")).isEqualTo("INVENTORY");

        List<String> expectedColumns = List.of("typeId", "typeName", "size", "total", "rented",
                "available", "needsRepair", "writtenOff", "utilizationPercent");
        assertThat(columns(body)).isEqualTo(expectedColumns);

        List<Map<String, Object>> rows = body.maps("$.rows");
        assertThat(rows).hasSize(4);
        assertThat(rows).allSatisfy(row ->
                assertThat(row.keySet()).containsExactlyInAnyOrderElementsOf(expectedColumns));

        @SuppressWarnings("unchecked")
        Map<String, Object> totals = (Map<String, Object>) body.value("$.totals");
        assertThat(totals.keySet()).containsExactlyInAnyOrder("total", "rented", "available",
                "needsRepair", "writtenOff", "utilizationPercent");
        assertThat(((Number) totals.get("total")).longValue()).isEqualTo(6L);
        assertThat(((Number) totals.get("rented")).longValue()).isEqualTo(2L);
        assertThat(((Number) totals.get("available")).longValue()).isEqualTo(1L);
        assertThat(((Number) totals.get("needsRepair")).longValue()).isEqualTo(1L);
        assertThat(((Number) totals.get("writtenOff")).longValue()).isZero();
        assertThat(((Number) totals.get("utilizationPercent")).doubleValue()).isEqualTo(33.33);
    }

    // Covers §14.8: неизвестный/отсутствующий type и from > to → 400.
    @Test
    void reportValidation() {
        LocalDate today = dbClock.now().toLocalDate();
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get(REPORTS, 400), "type");
        ProblemAssertions.validationError(api().withToken(manager).get(REPORTS + "?type=BOGUS", 400), "type");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(REPORTS + "?type=FINANCIAL&from=" + today.plusDays(3) + "&to=" + today, 400), "from");
    }

    // Covers §6.1 / §14.8: отчёт доступен только MANAGER.
    @Test
    void reportsAreManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get(REPORTS + "?type=FINANCIAL", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(REPORTS + "?type=FINANCIAL", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(REPORTS + "?type=FINANCIAL", 401), 401, "UNAUTHORIZED");
    }

    private static List<String> columns(JsonBody body) {
        return body.list("$.columns").stream().map(String::valueOf).toList();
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
package ru.itmo.is.m12;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-2, PLAYBOOK §14.8 (Financial), §15 M12 (критерий 2), D-ANL, Module M12.
 *
 * <p>{@code rows} — ровно три категории в порядке {@code rent_income, purchases, repairs};
 * {@code income = rent_income}, {@code expenses = purchases + repairs}, {@code profit = income - expenses}.
 * Период {@code [from 00:00, to+1d 00:00)}; seed-брони начинаются {@code now+1d}, поэтому без явного
 * периода {@code rent_income = 0}.
 */
class AnalyticsFinancialIT extends AbstractIntegrationTest {

    private static final String FINANCIAL = "/analytics/financial";

    @Autowired
    private DbClock dbClock;

    // Covers §14.8: 3 строки в порядке, дефолтный период без дохода.
    @Test
    void financialUsesDefaultPeriodAndRowOrder() {
        JsonBody body = api().withToken(manager()).getJson(FINANCIAL, 200);

        LocalDate today = dbClock.now().toLocalDate();
        assertThat(LocalDate.parse(body.text("$.from"))).isEqualTo(today.withDayOfMonth(1));
        assertThat(LocalDate.parse(body.text("$.to"))).isEqualTo(today);
        assertThat(body.value("$.spotId")).isNull();

        List<Map<String, Object>> rows = body.maps("$.rows");
        assertThat(rows).as("ровно 3 строки").hasSize(3);
        assertThat(categories(rows)).containsExactly("rent_income", "purchases", "repairs");
        assertThat(rows).allSatisfy(row ->
                assertThat(((Number) row.get("amount")).doubleValue()).as("дефолтный период пуст").isZero());

        assertThat(body.doubleValue("$.income")).isZero();
        assertThat(body.doubleValue("$.expenses")).isZero();
        assertThat(body.doubleValue("$.profit")).isZero();
        assertThat(body.raw()).contains("\"income\":0.00").contains("\"profit\":0.00");
    }

    // Covers §14.8: доход по броням, расходы = покупки + завершённые ремонты.
    @Test
    void financialAggregatesRevenueAndExpenses() {
        LocalDate today = dbClock.now().toLocalDate();
        String manager = manager();

        purchase(190.0, 5000.0);
        long repairId = JsonBody.of(api().withToken(manager)
                .post("/inventory/5/damage", Map.of("description", "Трещина"), 201)).longValue("$.id");
        api().withToken(manager).patch("/repair-requests/" + repairId, Map.of("price", 3000.0), 200);
        api().withToken(manager).post("/repair-requests/" + repairId + "/complete", null, 200);

        JsonBody body = api().withToken(manager)
                .getJson(FINANCIAL + "?from=" + today.minusDays(2) + "&to=" + today.plusDays(5), 200);

        List<Map<String, Object>> rows = body.maps("$.rows");
        assertThat(categories(rows)).containsExactly("rent_income", "purchases", "repairs");
        assertThat(amount(rows, "rent_income")).as("1500 + 2000 по BookingStart").isEqualTo(3500.0);
        assertThat(amount(rows, "purchases")).isEqualTo(5000.0);
        assertThat(amount(rows, "repairs")).as("завершённый ремонт в периоде").isEqualTo(3000.0);

        assertThat(body.doubleValue("$.income")).isEqualTo(3500.0);
        assertThat(body.doubleValue("$.expenses")).as("purchases + repairs").isEqualTo(8000.0);
        assertThat(body.doubleValue("$.profit")).isEqualTo(-4500.0);
        assertThat(body.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"amount\"\\s*:\\s*3500\\.00(?![0-9])")
                .containsPattern("\"amount\"\\s*:\\s*5000\\.00(?![0-9])")
                .containsPattern("\"amount\"\\s*:\\s*3000\\.00(?![0-9])")
                .containsPattern("\"expenses\"\\s*:\\s*8000\\.00(?![0-9])")
                .containsPattern("\"profit\"\\s*:\\s*-4500\\.00(?![0-9])");
    }

    // Covers §14.8: spotId фильтрует доход по текущему размещению предметов.
    @Test
    void spotFilterNarrowsRevenue() {
        LocalDate today = dbClock.now().toLocalDate();
        String manager = manager();
        String period = "?from=" + today.minusDays(2) + "&to=" + today.plusDays(5);

        JsonBody spotOne = api().withToken(manager).getJson(FINANCIAL + period + "&spotId=1", 200);
        assertThat(spotOne.longValue("$.spotId")).isEqualTo(1L);
        assertThat(amount(spotOne.maps("$.rows"), "rent_income"))
                .as("booking 1 — предмет точки 1").isEqualTo(1500.0);
        assertThat(spotOne.doubleValue("$.expenses")).isZero();

        JsonBody spotTwo = api().withToken(manager).getJson(FINANCIAL + period + "&spotId=2", 200);
        assertThat(amount(spotTwo.maps("$.rows"), "rent_income"))
                .as("booking 2 — предмет точки 2").isEqualTo(2000.0);
        assertThat(spotTwo.doubleValue("$.income")).isEqualTo(2000.0);
    }

    // Covers §14.8: from > to → 400 VALIDATION_ERROR (field=from).
    @Test
    void invalidPeriodIsRejected() {
        LocalDate today = dbClock.now().toLocalDate();

        var response = api().withToken(manager())
                .get(FINANCIAL + "?from=" + today.plusDays(5) + "&to=" + today, 400);

        ProblemAssertions.validationError(response, "from");
    }

    // Covers §6.1 / §14.8: отчёт доступен только MANAGER.
    @Test
    void financialIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get(FINANCIAL, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(FINANCIAL, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(FINANCIAL, 401), 401, "UNAUTHORIZED");
    }

    private void purchase(double size, double price) {
        Map<String, Object> item = new HashMap<>();
        item.put("typeId", 1L);
        item.put("size", size);
        item.put("bookingPercent", 0.0);
        item.put("purchasePrice", price);
        item.put("source", "AnalyticsSupplier");
        item.put("spotId", 1L);
        item.put("rentalPrice", 1500.0);

        api().withToken(manager())
                .post("/inventory/purchases", Map.of("items", List.of(item)), 201);
    }

    private static List<String> categories(List<Map<String, Object>> rows) {
        return rows.stream().map(row -> String.valueOf(row.get("category"))).toList();
    }

    private static double amount(List<Map<String, Object>> rows, String category) {
        return rows.stream()
                .filter(row -> category.equals(row.get("category")))
                .map(row -> ((Number) row.get("amount")).doubleValue())
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет строки " + category));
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
package ru.itmo.is.m8;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * Covers FR-ANL-1, AC-ANL-1, D-ANL, Module M8 (PLAYBOOK §8.2 Analytics, §8.4, §9/M8, §11).
 *
 * <p>Формулы D-ANL: период {@code [from 00:00, to+1day 00:00)}; {@code revenue} — сумма
 * {@code BookingPrice} по {@code BookingStart}; {@code expenses} — покупки (по {@code Date})
 * плюс завершённые ремонты (по {@code CompletedAt}); {@code profit = revenue - expenses}.
 * Фикстура {@code reset.sql}: брони 1500 и 2000 на {@code now+1d}, две аренды на точке 1,
 * одна открытая заявка на ремонт, 2 из 6 предметов в аренде.
 */
class DashboardIT extends AbstractIntegrationTest {

    private static final String DASHBOARD = "/analytics/dashboard";

    @Autowired
    private DbClock dbClock;

    // Covers AC-ANL-1: конверт Dashboard, дефолтный период и profit = revenue - expenses.
    @Test
    void dashboardReturnsContractFieldsAndDefaults() {
        JsonBody body = api().withToken(manager()).getJson(DASHBOARD, 200);

        @SuppressWarnings("unchecked")
        Map<String, Object> dashboard = (Map<String, Object>) body.value("$");
        assertThat(dashboard.keySet()).as("AC-ANL-1: все поля Dashboard")
                .contains("from", "to", "spotId", "revenue", "expenses", "profit", "rentsCount",
                        "bookingsCount", "returnsCount", "damagesCount", "writeOffsCount",
                        "purchasesCount", "repairsCount", "transfersCount", "utilizationPercent");

        LocalDate today = dbClock.now().toLocalDate();
        assertThat(LocalDate.parse(body.text("$.from")))
                .as("D-ANL: from = первое число текущего месяца")
                .isEqualTo(today.withDayOfMonth(1));
        assertThat(LocalDate.parse(body.text("$.to")))
                .as("D-ANL: to = текущая дата")
                .isEqualTo(today);
        assertThat(body.value("$.spotId")).as("без spotId фильтра нет").isNull();
        assertThat(body.raw()).as("null-поле присутствует в JSON").contains("\"spotId\":null");

        assertThat(body.doubleValue("$.profit"))
                .as("AC-ANL-1: profit = revenue - expenses")
                .isCloseTo(body.doubleValue("$.revenue") - body.doubleValue("$.expenses"), within(0.001));

        assertThat(body.raw()).as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"revenue\"\\s*:\\s*-?\\d+\\.\\d{2}(?!\\d)")
                .containsPattern("\"expenses\"\\s*:\\s*-?\\d+\\.\\d{2}(?!\\d)")
                .containsPattern("\"profit\"\\s*:\\s*-?\\d+\\.\\d{2}(?!\\d)")
                .containsPattern("\"utilizationPercent\"\\s*:\\s*-?\\d+\\.\\d{2}(?!\\d)");

        assertThat(body.doubleValue("$.utilizationPercent"))
                .as("D-ANL: 100 * rented / всего (2 из 6)")
                .isEqualTo(33.33)
                .isBetween(0.0, 100.0);
    }

    // Covers AC-ANL-1 / D-ANL: явный период и счётчики по фикстуре.
    @Test
    void explicitPeriodCountsFixtureData() {
        LocalDate today = dbClock.now().toLocalDate();

        JsonBody body = dashboard(today.minusDays(2), today.plusDays(5), null);

        assertThat(body.doubleValue("$.revenue")).as("1500 + 2000 по BookingStart").isEqualTo(3500.0);
        assertThat(body.longValue("$.bookingsCount")).isEqualTo(2L);
        assertThat(body.longValue("$.rentsCount")).as("обе аренды начинаются сегодня").isEqualTo(2L);
        assertThat(body.longValue("$.returnsCount")).as("startAt + duration сегодня").isEqualTo(2L);
        assertThat(body.longValue("$.damagesCount")).as("createdAt открытой заявки").isEqualTo(1L);
        assertThat(body.longValue("$.writeOffsCount")).isZero();
        assertThat(body.longValue("$.purchasesCount")).isZero();
        assertThat(body.longValue("$.repairsCount")).as("завершённых ремонтов нет").isZero();
        assertThat(body.longValue("$.transfersCount")).isZero();
        assertThat(body.doubleValue("$.expenses")).isZero();
        assertThat(body.doubleValue("$.profit")).isEqualTo(3500.0);
        assertThat(body.text("$.from")).isEqualTo(today.minusDays(2).toString());
        assertThat(body.text("$.to")).isEqualTo(today.plusDays(5).toString());
    }

    // Covers D-ANL: spotId фильтрует брони/аренды/повреждения/утилизацию по точке.
    @Test
    void spotFilterNarrowsAggregates() {
        LocalDate today = dbClock.now().toLocalDate();

        JsonBody spotOne = dashboard(today.minusDays(2), today.plusDays(5), 1L);
        assertThat(spotOne.longValue("$.spotId")).isEqualTo(1L);
        assertThat(spotOne.doubleValue("$.revenue")).as("booking 1 (item 2 на точке 1)").isEqualTo(1500.0);
        assertThat(spotOne.longValue("$.bookingsCount")).isEqualTo(1L);
        assertThat(spotOne.longValue("$.rentsCount")).isEqualTo(2L);
        assertThat(spotOne.longValue("$.returnsCount")).isEqualTo(2L);
        assertThat(spotOne.longValue("$.damagesCount")).as("заявка относится к предмету точки 2").isZero();
        assertThat(spotOne.doubleValue("$.utilizationPercent"))
                .as("на точке 1 четыре предмета, два в аренде")
                .isEqualTo(50.00);

        JsonBody spotTwo = dashboard(today.minusDays(2), today.plusDays(5), 2L);
        assertThat(spotTwo.doubleValue("$.revenue")).as("booking 2 (item 3 на точке 2)").isEqualTo(2000.0);
        assertThat(spotTwo.longValue("$.bookingsCount")).isEqualTo(1L);
        assertThat(spotTwo.longValue("$.rentsCount")).isZero();
        assertThat(spotTwo.longValue("$.damagesCount")).isEqualTo(1L);
        assertThat(spotTwo.doubleValue("$.utilizationPercent")).isZero();
    }

    // Covers D-ANL: expenses = покупки + завершённые ремонты; остальные счётчики.
    @Test
    void expensesIncludePurchasesAndCompletedRepairs() {
        LocalDate today = dbClock.now().toLocalDate();
        String manager = manager();

        // purchase 5000 (Date = CURRENT_DATE)
        Map<String, Object> purchaseItem = new HashMap<>();
        purchaseItem.put("typeId", 1L);
        purchaseItem.put("size", 190.0);
        purchaseItem.put("bookingPercent", 0.0);
        purchaseItem.put("purchasePrice", 5000.0);
        purchaseItem.put("source", "DashboardSupplier");
        purchaseItem.put("spotId", 1L);
        purchaseItem.put("rentalPrice", 1000.0);
        api().withToken(manager).post("/inventory/purchases", Map.of("items", java.util.List.of(purchaseItem)), 201);

        // completed repair 3000 (CompletedAt = now)
        api().withToken(manager).patch("/repair-requests/1", Map.of("price", 3000.0), 200);
        api().withToken(manager).post("/repair-requests/1/complete", null, 200);

        // write-off и перевозка в том же периоде
        api().withToken(manager).post("/inventory/5/write-off", Map.of("reason", "OVER_WORN"), 204);
        api().withToken(manager).post("/transfers",
                Map.of("senderSpotId", 1L, "recipientSpotId", 2L, "price", 500.0), 201);

        JsonBody body = dashboard(today.minusDays(2), today.plusDays(5), null);

        assertThat(body.doubleValue("$.revenue")).isEqualTo(3500.0);
        assertThat(body.doubleValue("$.expenses")).as("5000 (покупка) + 3000 (ремонт)").isEqualTo(8000.0);
        assertThat(body.doubleValue("$.profit")).as("profit = revenue - expenses").isEqualTo(-4500.0);
        assertThat(body.longValue("$.purchasesCount")).isEqualTo(1L);
        assertThat(body.longValue("$.repairsCount")).isEqualTo(1L);
        assertThat(body.longValue("$.damagesCount")).as("заявка создана в периоде").isEqualTo(1L);
        assertThat(body.longValue("$.writeOffsCount")).isEqualTo(1L);
        assertThat(body.longValue("$.transfersCount")).as("перевозки считаются без фильтра по дате")
                .isEqualTo(1L);
        assertThat(body.longValue("$.bookingsCount")).isEqualTo(2L);
        assertThat(body.longValue("$.rentsCount")).isEqualTo(2L);
        assertThat(body.doubleValue("$.utilizationPercent"))
                .as("покупка добавила 7-й предмет: 100 * 2 / 7 = 28.57")
                .isEqualTo(28.57);

        JsonBody otherSpot = dashboard(today.minusDays(2), today.plusDays(5), 3L);
        assertThat(otherSpot.longValue("$.transfersCount"))
                .as("точка 3 не участвует в перевозке").isZero();
    }

    // Covers FR-ANL-1: from > to → 400 VALIDATION_ERROR (field=from).
    @Test
    void invalidPeriodIsRejected() {
        LocalDate today = dbClock.now().toLocalDate();

        var response = api().withToken(manager())
                .get(DASHBOARD + "?from=" + today.plusDays(5) + "&to=" + today, 400);

        ProblemAssertions.validationError(response, "from");
    }

    // fixes #16/#5: выручка по точке — брони плюс закрытые аренды (Price/CompletedAt).
    @Test
    void revenueIncludesReturnedRents() {
        LocalDate today = dbClock.now().toLocalDate();

        jdbc().update(
                "INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, "
                        + "startat, price, completedat) VALUES (?, 2, ?, 1, INTERVAL '4 hours', "
                        + "'completed', LOCALTIMESTAMP - INTERVAL '9 hours', 750.0, "
                        + "LOCALTIMESTAMP - INTERVAL '5 hours')",
                TestTokens.CLIENT_ID, TestTokens.CASHIER_ID);

        JsonBody body = dashboard(today.minusDays(2), today.plusDays(5), null);
        assertThat(body.doubleValue("$.revenue")).as("3500 (брони) + 750 (аренда)").isEqualTo(4250.0);

        JsonBody spotOne = dashboard(today.minusDays(2), today.plusDays(5), 1L);
        assertThat(spotOne.doubleValue("$.revenue")).as("1500 (бронь) + 750 (аренда)").isEqualTo(2250.0);

        JsonBody spotTwo = dashboard(today.minusDays(2), today.plusDays(5), 2L);
        assertThat(spotTwo.doubleValue("$.revenue")).isEqualTo(2000.0);
    }

    // Covers §6.1 / AC-ANL-1: дашборд доступен только MANAGER.
    @Test
    void dashboardIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get(DASHBOARD, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get(DASHBOARD, 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(DASHBOARD, 401), 401, "UNAUTHORIZED");
    }

    private JsonBody dashboard(LocalDate from, LocalDate to, Long spotId) {
        StringBuilder path = new StringBuilder(DASHBOARD)
                .append("?from=").append(from)
                .append("&to=").append(to);
        if (spotId != null) {
            path.append("&spotId=").append(spotId);
        }
        return api().withToken(manager()).getJson(path.toString(), 200);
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
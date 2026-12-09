package ru.itmo.is.m16;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-ANL-9, PLAYBOOK §19.6.2 (D-P2-05, P2-09/P2-13/P2-15), §20 M16 (критерий 4),
 * OI-P2-3/OI-P2-10, Module M16.
 *
 * <p>{@code base = avg(Pricing) ?? avg(OpponentPrices)}; множители:
 * {@code demand >= 2*total && total > 0 → 1.15}, иначе {@code demand > 0 && utilization >= 0.7 → 1.10},
 * иначе {@code demand == 0 → 0.95}, иначе {@code 1.00}. Seed-пример:
 * {@code spot 1, type 1, size 160} → {@code 1725.00}.
 */
class PricingRecommendationIT extends AbstractIntegrationTest {

    private static final String PATH = "/analytics/pricing-recommendation";

    // Covers §19.6.2: seed-пример из PLAYBOOK (demand 13, total 1 → ×1.15).
    @Test
    void seedExampleReturnsRecommendedPrice() {
        JsonBody body = api().withToken(manager())
                .getJson(PATH + "?spotId=1&typeId=1&size=160", 200);

        assertThat(body.longValue("$.spotId")).isEqualTo(1L);
        assertThat(body.longValue("$.typeId")).isEqualTo(1L);
        assertThat(body.doubleValue("$.size")).isEqualTo(160.0);
        assertThat(body.doubleValue("$.currentPrice")).as("Pricing item 2 (type 1, size 160)").isEqualTo(1500.0);
        assertThat(body.doubleValue("$.minPrice")).isEqualTo(1500.0);
        assertThat(body.doubleValue("$.maxPrice")).isEqualTo(1500.0);
        assertThat(body.doubleValue("$.recommendedPrice")).as("1500 * 1.15").isEqualTo(1725.0);
        assertThat(body.text("$.reason")).as("reason непуст").isNotBlank();

        assertThat(body.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"currentPrice\"\\s*:\\s*1500\\.00(?![0-9])")
                .containsPattern("\"recommendedPrice\"\\s*:\\s*1725\\.00(?![0-9])");

    }

    // Covers §19.6.2: без size база считается по всем размерам типа на точке.
    @Test
    void withoutSizeUsesAllSizes() {
        JsonBody body = api().withToken(manager()).getJson(PATH + "?spotId=1&typeId=1", 200);

        assertThat(body.value("$.size")).as("size не задан").isNull();
        assertThat(body.doubleValue("$.currentPrice")).as("все три предмета типа 1 по 1500").isEqualTo(1500.0);
        assertThat(body.doubleValue("$.recommendedPrice")).isEqualTo(1725.0);
    }

    // Covers §19.6.2 п.3/п.4: fallback на цены конкурентов, если Pricing нет (demand 0 → ×0.95).
    @Test
    void fallsBackToCompetitorPrices() {
        jdbc().update("INSERT INTO opponentprices (inventorytype, opspotid, size, amount) "
                + "VALUES (3, 1, 165, 3000)");

        JsonBody body = api().withToken(manager())
                .getJson(PATH + "?spotId=1&typeId=3&size=165", 200);

        assertThat(body.value("$.currentPrice")).as("Pricing для типа 3 нет").isNull();
        assertThat(body.value("$.minPrice")).isNull();
        assertThat(body.value("$.maxPrice")).isNull();
        assertThat(body.doubleValue("$.recommendedPrice")).as("3000 * 0.95").isEqualTo(2850.0);
        assertThat(body.text("$.reason")).isNotBlank();
    }

    // Covers §19.6.2 п.7: demand == 0 → множитель 0.95.
    @Test
    void zeroDemandDiscountsPrice() {
        JsonBody body = api().withToken(manager())
                .getJson(PATH + "?spotId=2&typeId=2&size=175", 200);

        assertThat(body.doubleValue("$.currentPrice")).as("Pricing item 4").isEqualTo(2200.0);
        assertThat(body.doubleValue("$.recommendedPrice")).as("2200 * 0.95").isEqualTo(2090.0);
    }


    // Covers §19.6.2 п.7: demand > 0 и загрузка >= 70% (но demand < 2*total) → множитель 1.10.
    @Test
    void highUtilizationRaisesPrice() {
        seedSize(161.0, 10, 8);
        insertForecast(161, 1);

        JsonBody body = api().withToken(manager())
                .getJson(PATH + "?spotId=1&typeId=1&size=161", 200);

        assertThat(body.doubleValue("$.recommendedPrice"))
                .as("100 * 1.10 (utilization 8/10)").isEqualTo(110.0);
    }

    // Covers §19.6.2 п.7: demand > 0, низкая загрузка, demand < 2*total → множитель 1.00.
    @Test
    void balancedDemandKeepsPrice() {
        seedSize(162.0, 10, 1);
        insertForecast(162, 1);

        JsonBody body = api().withToken(manager())
                .getJson(PATH + "?spotId=1&typeId=1&size=162", 200);

        assertThat(body.doubleValue("$.recommendedPrice"))
                .as("100 * 1.00 (utilization 1/10)").isEqualTo(100.0);
    }

    // Covers P2-09/P2-15: два разных 404 различаются по detail.
    @Test
    void notFoundDetailsAreDistinct() {
        JsonBody spotMissing = ProblemAssertions.problem(api().withToken(manager())
                .get(PATH + "?spotId=999999&typeId=1", 404), 404, "NOT_FOUND");
        assertThat(spotMissing.text("$.detail")).contains("Точка проката не найдена");

        JsonBody noData = ProblemAssertions.problem(api().withToken(manager())
                .get(PATH + "?spotId=3&typeId=3", 404), 404, "NOT_FOUND");
        assertThat(noData.text("$.detail")).contains("Нет данных для рекомендации цены");
    }

    // Covers P2-13: обязательные spotId/typeId и size > 0 → 400 VALIDATION_ERROR.
    @Test
    void validation() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .get(PATH + "?spotId=1&typeId=1&size=0", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(PATH + "?spotId=1&typeId=1&size=-5", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(PATH + "?typeId=1", 400), "spotId");
        ProblemAssertions.validationError(api().withToken(manager)
                .get(PATH + "?spotId=1", 400), "typeId");
    }

    // Covers §6.1: рекомендация цены — только MANAGER.
    @Test
    void recommendationIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier())
                .get(PATH + "?spotId=1&typeId=1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client())
                .get(PATH + "?spotId=1&typeId=1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get(PATH + "?spotId=1&typeId=1", 401), 401, "UNAUTHORIZED");
    }

    /** 10 предметов (type 1, size) на точке 1 с тарифом 100, из них {@code rented} — в аренде. */
    private void seedSize(double size, int total, int rented) {
        jdbc().update("INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                + "SELECT 1, ?, 'available', 'good', 0.0 FROM generate_series(1, ?)",
                (float) size, total);
        jdbc().update("INSERT INTO instock (spotid, inventoryid) SELECT 1, id FROM inventory WHERE size = ?",
                (float) size);
        jdbc().update("INSERT INTO pricing (inventoryid, spotid, price) "
                + "SELECT id, 1, 100.0 FROM inventory WHERE size = ?", (float) size);
        jdbc().update("UPDATE inventory SET state = 'rented' WHERE id IN ("
                + "SELECT id FROM inventory WHERE size = ? ORDER BY id LIMIT ?)", (float) size, rented);
    }

    private void insertForecast(int size, int amount) {
        jdbc().update("INSERT INTO demandforecast (inventorytype, spotid, size, amount, forecastdate) "
                + "VALUES (1, 1, ?, ?, CURRENT_DATE + 1)", size, amount);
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
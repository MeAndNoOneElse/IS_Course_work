package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-RNT-5, AC-RNT-4, AC-RNT-5, Module M6 (PLAYBOOK §8.2 Rents, §8.3, §8.4, §6.3 п.4).
 *
 * <p>Возврат — {@code return_inventory_from_rent}; при {@code damaged=true} сервис в той же
 * транзакции создаёт {@code RepairRequest(Price=0, Status=pending)}.
 */
class RentReturnIT extends AbstractIntegrationTest {

    // Covers AC-RNT-4: возврат без повреждения → COMPLETED, предмет свободен.
    @Test
    void returnWithoutDamageCompletesRentAndReleasesInventory() {
        var response = api().withToken(cashier()).post("/rents/1/return", Map.of("damaged", false), 200);

        JsonBody body = JsonBody.of(response);
        assertThat(body.longValue("$.id")).isEqualTo(1L);
        assertThat(body.text("$.state")).as("AC-CROSS-4").isEqualTo("COMPLETED");
        assertThat(body.text("$.inventoryState")).isEqualTo("AVAILABLE");
        assertThat(body.value("$.repairRequestId")).as("AC-RNT-4: repairRequestId = null").isNull();

        assertThat(text("SELECT state::text FROM rent WHERE id = 1")).isEqualTo("completed");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 1"))
                .as("будущих броней нет → available")
                .isEqualTo("available");
        assertThat(count("SELECT COUNT(*) FROM repairrequest WHERE inventoryid = 1")).isZero();
    }

    // Covers AC-RNT-4: при будущей брони предмет остаётся booked.
    @Test
    void returnKeepsBookedWhenFutureBookingExists() {
        jdbc().update("INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                + "VALUES (?, 1, LOCALTIMESTAMP + INTERVAL '2 days', "
                + "LOCALTIMESTAMP + INTERVAL '2 days 4 hours', 1500.0)", TestTokens.CLIENT_ID);

        JsonBody body = JsonBody.of(api().withToken(cashier())
                .post("/rents/1/return", Map.of("damaged", false), 200));

        assertThat(body.text("$.state")).isEqualTo("COMPLETED");
        assertThat(body.text("$.inventoryState")).as("AC-RNT-4: будущая бронь → booked")
                .isEqualTo("BOOKED");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 1")).isEqualTo("booked");
    }

    // Covers AC-RNT-5 / §6.3 п.4: возврат с повреждением создаёт заявку на ремонт.
    @Test
    void returnWithDamageCreatesRepairRequest() {
        long rentId = issue(5L);

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", true, "description", "Трещина на канте"), 200));

        assertThat(body.text("$.state")).isEqualTo("COMPLETED");
        assertThat(body.text("$.inventoryState")).isEqualTo("NEEDS_REPAIR");
        long repairRequestId = body.longValue("$.repairRequestId");
        assertThat(repairRequestId).as("AC-RNT-5: repairRequestId не null").isPositive();

        Map<String, Object> request = jdbc().queryForMap(
                "SELECT inventoryid, price, status::text AS status, description, repaircenterid "
                        + "FROM repairrequest WHERE id = ?", repairRequestId);
        assertThat(((Number) request.get("inventoryid")).longValue()).isEqualTo(5L);
        assertThat(((Number) request.get("price")).doubleValue()).as("AC-RNT-5: price = 0").isZero();
        assertThat(request.get("status")).isEqualTo("pending");
        assertThat(request.get("description")).isEqualTo("Трещина на канте");
        assertThat(request.get("repaircenterid")).isNull();

        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("needs_repair");
        assertThat(text("SELECT condition::text FROM inventory WHERE id = 5")).isEqualTo("damaged");
        assertThat(text("SELECT state::text FROM rent WHERE id = ?", rentId)).isEqualTo("completed");
    }

    // Covers FR-RNT-5: damaged=false игнорирует description и не создаёт заявку.
    @Test
    void descriptionIsIgnoredWhenNotDamaged() {
        long rentId = issue(5L);

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", false, "description", "игнорируется"), 200));

        assertThat(body.text("$.inventoryState")).isEqualTo("AVAILABLE");
        assertThat(body.value("$.repairRequestId")).isNull();
        assertThat(count("SELECT COUNT(*) FROM repairrequest WHERE inventoryid = 5")).isZero();
    }

    // Covers AC-RNT-5: повторный возврат → 409 RENT_ALREADY_CLOSED.
    @Test
    void repeatedReturnIsConflict() {
        api().withToken(cashier()).post("/rents/1/return", Map.of("damaged", false), 200);

        ProblemAssertions.problem(api().withToken(cashier())
                .post("/rents/1/return", Map.of("damaged", false), 409), 409, "RENT_ALREADY_CLOSED");
    }

    // Covers §8.3: damaged=true требует непустой description (field=description).
    @Test
    void damageWithoutDescriptionIsValidationError() {
        long rentId = issue(5L);
        String cashier = cashier();

        ProblemAssertions.validationError(api().withToken(cashier).post("/rents/" + rentId + "/return",
                Map.of("damaged", true), 400), "description");
        ProblemAssertions.validationError(api().withToken(cashier).post("/rents/" + rentId + "/return",
                Map.of("damaged", true, "description", "   "), 400), "description");

        assertThat(text("SELECT state::text FROM rent WHERE id = ?", rentId))
                .as("неуспешный возврат не закрывает аренду")
                .isEqualTo("active");
        assertThat(text("SELECT state::text FROM inventory WHERE id = 5")).isEqualTo("rented");
    }

    // Covers FR-RNT-5: аренда не на точке сотрудника → 403.
    @Test
    void returnOutsideOwnSpotIsForbidden() {
        long rentId = jdbc().queryForObject(
                "INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat) "
                        + "VALUES (?, 3, ?, 2, INTERVAL '4 hours', 'active', LOCALTIMESTAMP - INTERVAL '1 hour') "
                        + "RETURNING id", Long.class, TestTokens.ANNA_ID, TestTokens.CASHIER_ID);

        ProblemAssertions.problem(api().withToken(cashier())
                .post("/rents/" + rentId + "/return", Map.of("damaged", false), 403), 403, "FORBIDDEN");
    }

    // Covers FR-RNT-5: несуществующая аренда → 404.
    @Test
    void returnUnknownRentIsNotFound() {
        ProblemAssertions.problem(api().withToken(cashier())
                .post("/rents/999999/return", Map.of("damaged", false), 404), 404, "NOT_FOUND");
    }

    // Covers §6.1: возврат требует аутентификации.
    @Test
    void returnRequiresAuthentication() {
        ProblemAssertions.problem(api().post("/rents/1/return", Map.of("damaged", false), 401),
                401, "UNAUTHORIZED");
    }

    // fixes #16: досрочный возврат — пропорционально фактическому времени (по часам, вверх).
    @Test
    void earlyReturnProratesByActualHours() {
        setPricing(1L, 375.0);
        long rentId = jdbcRentStartedAgo("1 hours 50 minutes", "4 hours");

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", false, "earlyReturn", true), 200));

        assertThat(body.doubleValue("$.paidPrice")).as("375 × 2 часа").isEqualTo(750.0);
        assertThat(body.text("$.state")).isEqualTo("COMPLETED");
        assertThat(returnedPrice(rentId)).isEqualTo(750.0);
        assertThat(returnedCompletedAt(rentId)).as("момент возврата фиксируется").isNotNull();
    }

    // fixes #16: возврат через секунды после выдачи тарифицируется не менее чем за 1 час.
    @Test
    void earlyReturnIsNeverCheaperThanOneHour() {
        long rentId = issue(5L);

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", false, "earlyReturn", true), 200));

        assertThat(body.doubleValue("$.paidPrice")).as("тариф инвентаря 5 = 1500 × 1 час")
                .isEqualTo(1500.0);
        assertThat(returnedPrice(rentId)).isEqualTo(1500.0);
    }

    // fixes #16: досрочный флаг позже планового времени даёт полную, а не завышенную сумму.
    @Test
    void earlyReturnNeverExceedsFullPrice() {
        setPricing(1L, 375.0);
        long rentId = jdbcRentStartedAgo("5 hours", "4 hours");

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", false, "earlyReturn", true), 200));

        assertThat(body.doubleValue("$.paidPrice")).as("375 × 4 часа (полная стоимость)")
                .isEqualTo(1500.0);
    }

    // fixes #16: обычный (не досрочный) возврат фиксирует полную плановую сумму.
    @Test
    void normalReturnRecordsFullPlannedPrice() {
        setPricing(1L, 375.0);
        long rentId = jdbcRentStartedAgo("1 hours 50 minutes", "4 hours");

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", false), 200));

        assertThat(body.doubleValue("$.paidPrice")).as("375 × 4 часа").isEqualTo(1500.0);
    }

    // fixes #16: без тарифа в базе сумма фиксируется как 0.00.
    @Test
    void returnWithoutTariffRecordsZero() {
        jdbc().update("DELETE FROM pricing WHERE inventoryid = 1 AND spotid = 1");
        long rentId = jdbcRentStartedAgo("1 hours 50 minutes", "4 hours");

        JsonBody body = JsonBody.of(api().withToken(cashier()).post("/rents/" + rentId + "/return",
                Map.of("damaged", false), 200));

        assertThat(body.doubleValue("$.paidPrice")).isEqualTo(0.0);
        assertThat(returnedPrice(rentId)).isZero();
    }

    private long issue(long inventoryId) {
        Map<String, Object> rent = new HashMap<>();
        rent.put("clientId", TestTokens.CLIENT_ID);
        rent.put("inventoryId", inventoryId);
        rent.put("spotId", 1L);
        rent.put("durationHours", 4);
        return JsonBody.of(api().withToken(cashier()).post("/rents", rent, 201)).longValue("$.id");
    }

    private void setPricing(long inventoryId, double price) {
        jdbc().update("UPDATE pricing SET price = ? WHERE inventoryid = ? AND spotid = 1",
                price, inventoryId);
    }

    private long jdbcRentStartedAgo(String startedAgo, String duration) {
        return jdbc().queryForObject(
                "INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat) "
                        + "VALUES (?, 1, ?, 1, INTERVAL '" + duration + "', 'active', "
                        + "LOCALTIMESTAMP - INTERVAL '" + startedAgo + "') RETURNING id",
                Long.class, TestTokens.ANNA_ID, TestTokens.CASHIER_ID);
    }

    private double returnedPrice(long rentId) {
        Double value = jdbc().queryForObject(
                "SELECT price FROM rent WHERE id = ?", Double.class, rentId);
        return value == null ? 0.0 : value;
    }

    private java.time.LocalDateTime returnedCompletedAt(long rentId) {
        return jdbc().queryForObject(
                "SELECT completedat FROM rent WHERE id = ?", java.time.LocalDateTime.class, rentId);
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }
}
package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-REP-2, Module M6 (PLAYBOOK §8.2 Repairs, §8.4).
 */
class RepairGetIT extends AbstractIntegrationTest {

    // Covers FR-REP-2 / §8.4: менеджер читает заявку предмета другой точки.
    @Test
    void managerReadsRequest() {
        JsonBody request = api().withToken(manager()).getJson("/repair-requests/1", 200);

        assertThat(request.longValue("$.id")).isEqualTo(1L);
        assertThat(request.longValue("$.inventoryId")).isEqualTo(4L);
        assertThat(request.text("$.typeName")).isEqualTo("Лыжи горные");
        assertThat(request.doubleValue("$.size")).isEqualTo(175.0);
        assertThat(request.longValue("$.spotId")).isEqualTo(2L);
        assertThat(request.longValue("$.repairCenterId")).isEqualTo(1L);
        assertThat(request.text("$.repairCenterAddress")).isEqualTo("Промзона, ангар 4");
        assertThat(request.doubleValue("$.price")).isZero();
        assertThat(request.raw())
                .as("REQ §3.1/D-26: деньги — ровно 2 знака")
                .containsPattern("\"price\"\\s*:\\s*0\\.00(?![0-9])");
        assertThat(request.text("$.status")).as("AC-CROSS-4").isEqualTo("PENDING");
        assertThat(request.text("$.description")).isNotBlank();
        assertThat(request.text("$.createdAt")).isNotNull();
        assertThat(request.value("$.completedAt")).isNull();
        assertThat(request.raw()).contains("\"completedAt\":null");
    }

    // Covers FR-REP-2: заявка вне своей точки → 403 (кассир и техник точки 1).
    @Test
    void foreignSpotRequestIsForbidden() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/repair-requests/1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(login(TestTokens.TECHNICIAN_EMAIL)).get("/repair-requests/1", 403),
                403, "FORBIDDEN");
    }

    // Covers FR-REP-2: заявка на своей точке доступна сотруднику.
    @Test
    void ownSpotRequestIsReadable() {
        long requestId = JsonBody.of(api().withToken(cashier()).post("/inventory/5/damage",
                Map.of("description", "Трещина"), 201)).longValue("$.id");

        JsonBody request = api().withToken(cashier()).getJson("/repair-requests/" + requestId, 200);

        assertThat(request.longValue("$.id")).isEqualTo(requestId);
        assertThat(request.longValue("$.inventoryId")).isEqualTo(5L);
        assertThat(request.longValue("$.spotId")).isEqualTo(1L);
        assertThat(request.text("$.status")).isEqualTo("PENDING");
    }

    // Covers FR-REP-2: несуществующая заявка → 404 NOT_FOUND.
    @Test
    void unknownRequestIsNotFound() {
        var response = api().withToken(manager()).get("/repair-requests/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/repair-requests/999999");
    }

    // Covers §6.1: карточка заявки требует аутентификации.
    @Test
    void readingRequiresAuthentication() {
        ProblemAssertions.problem(api().get("/repair-requests/1", 401), 401, "UNAUTHORIZED");
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }

    private String cashier() {
        return login(TestTokens.CASHIER_EMAIL);
    }

    private String manager() {
        return login(TestTokens.MANAGER_EMAIL);
    }
}
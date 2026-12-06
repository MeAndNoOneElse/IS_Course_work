package ru.itmo.is.m14;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CLI-3, PLAYBOOK §19.3 (D-P2-03), §20 M14 (критерий 3), §21.1 (P2-16), OI-P2-1,
 * Module M14.
 *
 * <p>Фикстура: {@code rent 2} (client 3, item 6, startat −10h, 4h) → {@code overdueRents=1};
 * {@code booking 1/2} начинаются в будущем → {@code totalSpent=0.00}; {@code repairrequest 1}
 * относится к предмету, который client 1/3 не арендовали → {@code damagesCount=0}.
 * {@code reliabilityScore = clamp(0,100, 100 − 15·overdue − 10·damages)}.
 */
class ClientHistoryIT extends AbstractIntegrationTest {

    // Covers P2-06: client 3 — просроченная аренда, score = 85.
    @Test
    void historyOfClientWithOverdueRent() {
        JsonBody body = api().withToken(manager()).getJson("/clients/3/history", 200);

        @SuppressWarnings("unchecked")
        Map<String, Object> history = (Map<String, Object>) body.value("$");
        assertThat(history.keySet()).containsExactlyInAnyOrder("clientId", "rentsCount",
                "completedRents", "overdueRents", "damagesCount", "totalSpent", "lastRentAt",
                "reliabilityScore");

        assertThat(body.longValue("$.clientId")).isEqualTo(3L);
        assertThat(body.intValue("$.rentsCount")).isEqualTo(1);
        assertThat(body.intValue("$.completedRents")).isZero();
        assertThat(body.intValue("$.overdueRents")).as("rent 2: startat + 4h < now").isEqualTo(1);
        assertThat(body.intValue("$.damagesCount")).isZero();
        assertThat(body.doubleValue("$.totalSpent")).as("бронь в будущем не считается").isZero();
        assertThat(body.raw()).containsPattern("\"totalSpent\"\\s*:\\s*0\\.00(?![0-9])");
        assertThat(body.intValue("$.reliabilityScore")).as("100 - 15*1").isEqualTo(85);
        assertThat(body.text("$.lastRentAt")).isNotNull();
        assertThat(LocalDateTime.parse(body.text("$.lastRentAt"))).isNotNull();
    }

    // Covers P2-06: client 1 — активная аренда без просрочки, score = 100.
    @Test
    void historyOfClientWithActiveRentOnly() {
        JsonBody body = api().withToken(manager()).getJson("/clients/1/history", 200);

        assertThat(body.longValue("$.clientId")).isEqualTo(1L);
        assertThat(body.intValue("$.rentsCount")).isEqualTo(1);
        assertThat(body.intValue("$.completedRents")).isZero();
        assertThat(body.intValue("$.overdueRents")).as("rent 1: startat + 4h > now").isZero();
        assertThat(body.intValue("$.damagesCount")).isEqualTo(0);
        assertThat(body.doubleValue("$.totalSpent")).isZero();
        assertThat(body.intValue("$.reliabilityScore")).isEqualTo(100);
        assertThat(body.text("$.lastRentAt")).isNotNull();
    }

    // Covers P2-06: client 2 — аренд нет, lastRentAt = null, score = 100.
    @Test
    void historyOfClientWithoutRents() {
        JsonBody body = api().withToken(manager()).getJson("/clients/2/history", 200);

        assertThat(body.longValue("$.clientId")).isEqualTo(2L);
        assertThat(body.intValue("$.rentsCount")).isZero();
        assertThat(body.intValue("$.completedRents")).isZero();
        assertThat(body.intValue("$.overdueRents")).isZero();
        assertThat(body.intValue("$.damagesCount")).isZero();
        assertThat(body.doubleValue("$.totalSpent")).isZero();
        assertThat(body.value("$.lastRentAt")).as("аренд не было").isNull();
        assertThat(body.raw()).contains("\"lastRentAt\":null");
        assertThat(body.intValue("$.reliabilityScore")).isEqualTo(100);
    }

    // Covers FR-CLI-3: несуществующий клиент → 404 NOT_FOUND.
    @Test
    void unknownClientIsNotFound() {
        var response = api().withToken(manager()).get("/clients/999999/history", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/clients/999999/history");
    }

    // Covers §19.3 / §6.1: история — только MANAGER.
    @Test
    void historyIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/clients/1/history", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/clients/1/history", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/clients/1/history", 401), 401, "UNAUTHORIZED");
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
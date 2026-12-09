package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-RNT-2, AC-RNT-6, Module M6 (PLAYBOOK §8.2 Rents, §5.5 RentRepository.search).
 *
 * <p>Фикстура: rent 1 (client 1, item 1, spot 1, start now-2h, 4h) → ACTIVE;
 * rent 2 (client 3, item 6, spot 1, start now-10h, 4h) → OVERDUE.
 */
class RentListIT extends AbstractIntegrationTest {

    // Covers AC-RNT-6: вычисляемый state (ACTIVE/OVERDUE) и сортировка startAt desc, id desc.
    @Test
    void cashierSeesOwnSpotRentsWithComputedState() {
        JsonBody body = list(cashier(), "size=100");

        assertThat(ids(body)).as("startAt desc: rent 1 (now-2h) раньше rent 2 (now-10h)").containsExactly(1L, 2L);
        assertThat(body.maps("$.content")).allSatisfy(rent ->
                assertThat(((Number) rent.get("spotId")).longValue()).isEqualTo(1L));
        assertThat(stateOf(body, 1L)).as("now < startAt + 4h").isEqualTo("ACTIVE");
        assertThat(stateOf(body, 2L)).as("now > startAt + 4h").isEqualTo("OVERDUE");
        assertThat(body.maps("$.content")).allSatisfy(rent -> assertThat(rent.keySet()).contains(
                "id", "clientId", "clientName", "inventoryId", "typeName", "size", "employeeId",
                "employeeName", "spotId", "spotAddress", "durationHours", "state", "startAt", "dueAt"));
    }

    // Covers A-1: менеджер видит все аренды.
    @Test
    void managerSeesAllRents() {
        assertThat(ids(list(manager(), "size=100"))).containsExactly(1L, 2L);
    }

    // Covers FR-RNT-2 / REQ A-2: чужой spotId игнорируется для не-менеджера.
    @Test
    void cashierCannotWidenScopeWithSpotId() {
        assertThat(ids(list(cashier(), "spotId=2&size=100"))).containsExactly(1L, 2L);
    }

    // Covers AC-RNT-6: фильтр state работает по вычисленному значению.
    @Test
    void stateFilterUsesComputedValue() {
        String cashier = cashier();

        assertThat(ids(list(cashier, "state=OVERDUE&size=100"))).containsExactly(2L);
        // fixes round-3 #12: просроченные считаются активными.
        assertThat(ids(list(cashier, "state=ACTIVE&size=100"))).containsExactly(1L, 2L);
        assertThat(ids(list(cashier, "state=COMPLETED&size=100"))).isEmpty();

        api().withToken(cashier).post("/rents/1/return", Map.of("damaged", false), 200);

        assertThat(ids(list(cashier, "state=COMPLETED&size=100")))
                .as("после возврата rent 1 → COMPLETED")
                .containsExactly(1L);
        // fixes round-3 #12: rent 2 всё ещё просрочена, но считается активной.
        assertThat(ids(list(cashier, "state=ACTIVE&size=100"))).containsExactly(2L);
    }

    // Covers AC-CROSS-2: пагинация списка аренд.
    @Test
    void rentsArePaginated() {
        JsonBody page = list(manager(), "size=1&page=0");

        assertThat(page.maps("$.content")).hasSize(1);
        assertThat(page.intValue("$.page")).isZero();
        assertThat(page.intValue("$.size")).isEqualTo(1);
        assertThat(((Number) page.value("$.totalElements")).longValue()).isEqualTo(2L);
        assertThat(page.intValue("$.totalPages")).isEqualTo(2);
        assertThat(list(manager(), "size=1&page=1").maps("$.content")).hasSize(1);
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/rents?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/rents?page=-1", 400), "page");
    }

    // Covers §6.1: список аренд — только EMPLOYEE (включая MANAGER).
    @Test
    void listRequiresEmployeeRole() {
        ProblemAssertions.problem(api().withToken(client()).get("/rents", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/rents", 401), 401, "UNAUTHORIZED");
    }

    private JsonBody list(String accessToken, String query) {
        return api().withToken(accessToken).getJson("/rents?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(rent -> ((Number) rent.get("id")).longValue())
                .toList();
    }

    private static String stateOf(JsonBody body, long rentId) {
        return body.maps("$.content").stream()
                .filter(rent -> ((Number) rent.get("id")).longValue() == rentId)
                .map(rent -> String.valueOf(rent.get("state")))
                .findFirst()
                .orElseThrow(() -> new AssertionError("нет аренды id=" + rentId));
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
package ru.itmo.is.m9;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-EMP-2, PLAYBOOK §14.3 / §15 M9 (D-P1-06, OI-P1-12), Module M9.
 *
 * <p>Фикстура {@code reset.sql}: employee 1 — cashier (spot 1, «Петр Васильев»),
 * 2 — manager (spot 2, «Елена Морозова»), 3 — technician (spot 1, «Демо Техник»).
 */
class EmployeeListIT extends AbstractIntegrationTest {

    // Covers §14.3: конверт EmployeePage, сортировка по умолчанию (id asc) и поля EmployeeResponse.
    @Test
    void managerListsEmployeesWithPageEnvelope() {
        JsonBody body = list("size=100");

        List<Map<String, Object>> content = body.maps("$.content");
        assertThat(ids(body)).as("default sort: id asc").containsExactly(1L, 2L, 3L);
        assertThat(body.intValue("$.page")).isZero();
        assertThat(body.intValue("$.size")).isEqualTo(100);
        assertThat(((Number) body.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(body.intValue("$.totalPages")).isEqualTo(1);

        Map<String, Object> cashier = content.get(0);
        assertThat(cashier.keySet()).contains("id", "name", "email", "position", "spotId", "spotAddress");
        assertThat(cashier.get("name")).isEqualTo("Петр Васильев");
        assertThat(cashier.get("email")).isEqualTo("cashier@demo.ru");
        assertThat(cashier.get("position")).isEqualTo("CASHIER");
        assertThat(((Number) cashier.get("spotId")).longValue()).isEqualTo(1L);
        assertThat(cashier.get("spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");

        Map<String, Object> manager = content.get(1);
        assertThat(manager.get("position")).isEqualTo("MANAGER");
        assertThat(manager.get("spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");

        assertThat(body.raw()).as("NFR-6: хэши паролей не отдаются").doesNotContain("$2");
    }

    // Covers §14.3 / AC-CROSS-2: пагинация employees.
    @Test
    void employeesArePaginated() {
        JsonBody first = list("page=0&size=2");
        assertThat(ids(first)).containsExactly(1L, 2L);
        assertThat(((Number) first.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(first.intValue("$.totalPages")).isEqualTo(2);

        JsonBody second = list("page=1&size=2");
        assertThat(ids(second)).containsExactly(3L);
        assertThat(second.intValue("$.page")).isEqualTo(1);
    }

    // Covers §14.3: фильтры position (UPPERCASE) и spotId.
    @Test
    void positionAndSpotFilters() {
        assertThat(ids(list("position=CASHIER&size=100"))).containsExactly(1L);
        assertThat(ids(list("position=MANAGER&size=100"))).containsExactly(2L);
        assertThat(ids(list("position=TECHNICIAN&size=100"))).containsExactly(3L);
        assertThat(ids(list("spotId=1&size=100"))).containsExactlyInAnyOrder(1L, 3L);
        assertThat(ids(list("spotId=2&size=100"))).containsExactly(2L);
        assertThat(ids(list("position=CASHIER&spotId=1&size=100"))).containsExactly(1L);
        assertThat(ids(list("spotId=999999&size=100"))).isEmpty();
    }

    // Covers §14.3: search — ILIKE по Name/Email, нечувствителен к регистру, blank = без фильтра.
    @Test
    void searchMatchesNameOrEmailIgnoringCase() {
        assertThat(ids(list("search=Петр&size=100"))).containsExactly(1L);
        assertThat(ids(list("search=ПЕТР&size=100"))).as("ILIKE").containsExactly(1L);
        assertThat(ids(list("search=manager@&size=100"))).as("по email").containsExactly(2L);
        assertThat(ids(list("search=Морозова&size=100"))).containsExactly(2L);
        assertThat(ids(list("search=nobody&size=100"))).isEmpty();
        assertThat(ids(list("search=&size=100"))).as("blank = без фильтра").hasSize(3);
    }

    // Covers D-P1-06 / OI-P1-12: sort по белому списку id/name/email/position, default id,asc.
    @Test
    void sortFollowsWhitelist() {
        assertThat(ids(list("sort=id,desc&size=100"))).containsExactly(3L, 2L, 1L);
        assertThat(ids(list("sort=name,asc&size=100")))
                .as("Демо Техник, Елена Морозова, Петр Васильев")
                .containsExactly(3L, 2L, 1L);
        assertThat(ids(list("sort=email,desc&size=100")))
                .as("technician@ > manager@ > cashier@")
                .containsExactly(3L, 2L, 1L);
        assertThat(ids(list("sort=position,asc&size=100"))).hasSize(3);
    }

    // Covers D-P1-06 / §8.1 (M-01R): невалидный sort → 400 (field=sort).
    @Test
    void invalidSortIsRejected() {
        ProblemAssertions.validationError(api().withToken(manager()).get("/employees?sort=bogus", 400), "sort");
        ProblemAssertions.validationError(api().withToken(manager()).get("/employees?sort=", 400), "sort");
        ProblemAssertions.validationError(api().withToken(manager()).get("/employees?sort=id&sort=name", 400),
                "sort");
    }

    // Covers AC-CROSS-2 / P1-04: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        ProblemAssertions.validationError(api().withToken(manager()).get("/employees?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager()).get("/employees?page=-1", 400), "page");
    }

    // Covers §14.3 / §6.1: список сотрудников — только MANAGER.
    @Test
    void listIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/employees", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/employees", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/employees", 401), 401, "UNAUTHORIZED");
    }

    private JsonBody list(String query) {
        return api().withToken(manager()).getJson("/employees?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(employee -> ((Number) employee.get("id")).longValue())
                .toList();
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
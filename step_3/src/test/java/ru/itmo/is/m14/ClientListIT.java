package ru.itmo.is.m14;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CLI-1, PLAYBOOK §19.3 (D-P2-12), §20 M14 (критерий 2), Module M14.
 *
 * <p>Фикстура {@code reset.sql}: client 1 — «Иван Иванов», 2 — «Анна Смирнова»,
 * 3 — «Демо Клиент» (client@demo.ru).
 */
class ClientListIT extends AbstractIntegrationTest {

    // Covers FR-CLI-1: конверт ClientPage, сортировка id asc, поля ClientResponse.
    @Test
    void managerListsClientsWithPageEnvelope() {
        JsonBody body = list("size=100");

        List<Map<String, Object>> content = body.maps("$.content");
        assertThat(ids(body)).as("id asc").containsExactly(1L, 2L, 3L);
        assertThat(body.intValue("$.page")).isZero();
        assertThat(body.intValue("$.size")).isEqualTo(100);
        assertThat(((Number) body.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(body.intValue("$.totalPages")).isEqualTo(1);

        Map<String, Object> first = content.get(0);
        assertThat(first.keySet()).as("ClientResponse: id/name/email").containsExactlyInAnyOrder(
                "id", "name", "email");
        assertThat(first.get("name")).isEqualTo("Иван Иванов");
        assertThat(first.get("email")).isEqualTo("ivan.i@example.com");
        assertThat(content.get(2).get("email")).isEqualTo("client@demo.ru");
        assertThat(body.raw()).as("NFR-6: пароли/хэши не отдаются")
                .doesNotContain("$2")
                .doesNotContain("psswrd");
    }

    // Covers FR-CLI-1: search — ILIKE по Name/Email, регистронезависимо, blank = без фильтра.
    @Test
    void searchMatchesNameOrEmailIgnoringCase() {
        assertThat(ids(list("search=Анна&size=100"))).containsExactly(2L);
        assertThat(ids(list("search=анна&size=100"))).as("ILIKE по имени").containsExactly(2L);
        assertThat(ids(list("search=ANNA&size=100"))).as("ILIKE по email").containsExactly(2L);
        assertThat(ids(list("search=Иван&size=100"))).containsExactly(1L);
        assertThat(ids(list("search=demo&size=100"))).containsExactly(3L);
        assertThat(ids(list("search=nobody&size=100"))).isEmpty();
        assertThat(ids(list("search=&size=100"))).as("blank = без фильтра").hasSize(3);
    }

    // Covers AC-CROSS-2: пагинация клиентов.
    @Test
    void clientsArePaginated() {
        JsonBody first = list("page=0&size=2");
        assertThat(ids(first)).containsExactly(1L, 2L);
        assertThat(((Number) first.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(first.intValue("$.totalPages")).isEqualTo(2);

        JsonBody second = list("page=1&size=2");
        assertThat(ids(second)).containsExactly(3L);
        assertThat(second.intValue("$.page")).isEqualTo(1);
    }

    // Covers AC-CROSS-2 / P2-13: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/clients?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/clients?page=-1", 400), "page");
    }

    // Covers §19.3 / §6.1: список клиентов — только MANAGER.
    @Test
    void listIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/clients", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/clients", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/clients", 401), 401, "UNAUTHORIZED");
    }

    private JsonBody list(String query) {
        return api().withToken(manager()).getJson("/clients?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(client -> ((Number) client.get("id")).longValue())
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
package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-REP-1, AC-REP-1, Module M6 (PLAYBOOK §8.2 Repairs, §9/M6, §5.5 RepairSpecifications).
 *
 * <p>Фикстура: repairrequest 1 — item 4 (spot 2, {@code pending}). Заявки фильтруются по текущему
 * размещению предмета ({@code InStock}); сортировка {@code createdAt desc, id desc}.
 */
class RepairListIT extends AbstractIntegrationTest {

    // Covers AC-REP-1: кассир точки 1 не видит заявку предмета точки 2.
    @Test
    void cashierSeesOnlyOwnSpotRequests() {
        assertThat(ids(list(cashier(), "size=100")))
                .as("AC-REP-1: заявка 1 относится к предмету точки 2")
                .isEmpty();
    }

    // Covers AC-REP-1: техник точки 1 — та же область видимости.
    @Test
    void technicianSeesOnlyOwnSpotRequests() {
        assertThat(ids(list(login(TestTokens.TECHNICIAN_EMAIL), "size=100"))).isEmpty();
    }

    // Covers A-1: менеджер видит все заявки.
    @Test
    void managerSeesAllRequests() {
        assertThat(ids(list(manager(), "size=100"))).containsExactly(1L);
    }

    // Covers AC-REP-1: после повреждения предмета на своей точке заявка становится видимой.
    @Test
    void requestAppearsAfterDamageOnOwnSpot() {
        long requestId = damageItem(5L);

        JsonBody body = list(cashier(), "size=100");

        assertThat(ids(body)).as("заявка на предмет точки 1").containsExactly(requestId);
        assertThat(body.maps("$.content")).allSatisfy(request ->
                assertThat(((Number) request.get("spotId")).longValue()).isEqualTo(1L));
    }

    // Covers FR-REP-1: фильтр status (UPPERCASE) и сортировка createdAt desc.
    @Test
    void statusFilterAndSorting() {
        String manager = manager();
        assertThat(ids(list(manager, "status=PENDING&size=100"))).containsExactly(1L);
        assertThat(ids(list(manager, "status=IN_PROGRESS&size=100"))).isEmpty();

        long newest = damageItem(5L);
        long oldest = insertRequest(6L, "старая заявка", "-1 day");

        List<Map<String, Object>> content = list(manager, "size=100").maps("$.content");
        assertThat(ids(list(manager, "size=100"))).as("createdAt desc").containsExactly(newest, 1L, oldest);

        List<LocalDateTime> createdAt = content.stream()
                .map(request -> LocalDateTime.parse(String.valueOf(request.get("createdAt"))))
                .toList();
        assertThat(createdAt).isSortedAccordingTo((left, right) -> right.compareTo(left));
    }

    // Covers AC-CROSS-2: пагинация заявок.
    @Test
    void requestsArePaginated() {
        damageItem(5L);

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

        ProblemAssertions.validationError(api().withToken(manager).get("/repair-requests?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/repair-requests?page=-1", 400), "page");
    }

    // Covers §6.1: список заявок — только EMPLOYEE (включая MANAGER).
    @Test
    void listRequiresEmployeeRole() {
        ProblemAssertions.problem(api().withToken(client()).get("/repair-requests", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/repair-requests", 401), 401, "UNAUTHORIZED");
    }

    private long damageItem(long inventoryId) {
        return JsonBody.of(api().withToken(cashier()).post("/inventory/" + inventoryId + "/damage",
                Map.of("description", "Повреждение при осмотре"), 201)).longValue("$.id");
    }

    private long insertRequest(long inventoryId, String description, String createdAtOffset) {
        return jdbc().queryForObject(
                "INSERT INTO repairrequest (repaircenterid, inventoryid, price, status, description, createdat) "
                        + "VALUES (1, ?, 0.0, 'pending', ?, LOCALTIMESTAMP + CAST(? AS interval)) RETURNING id",
                Long.class, inventoryId, description, createdAtOffset);
    }

    private JsonBody list(String accessToken, String query) {
        return api().withToken(accessToken).getJson("/repair-requests?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(request -> ((Number) request.get("id")).longValue())
                .toList();
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }

    private String client() {
        return login(TestTokens.CLIENT_EMAIL);
    }

    private String cashier() {
        return login(TestTokens.CASHIER_EMAIL);
    }

    private String manager() {
        return login(TestTokens.MANAGER_EMAIL);
    }
}
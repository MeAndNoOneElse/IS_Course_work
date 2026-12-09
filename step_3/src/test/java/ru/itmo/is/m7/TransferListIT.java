package ru.itmo.is.m7;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-TRF-1, Module M7 (PLAYBOOK §8.2 Transfers, §9/M7).
 *
 * <p>MANAGER видит все перевозки; не-MANAGER — только те, где его точка является отправителем
 * или получателем. Сортировка {@code id desc}.
 */
class TransferListIT extends AbstractIntegrationTest {

    // Covers FR-TRF-1: область видимости MANAGER vs EMPLOYEE (spot 1).
    @Test
    void employeeSeesOnlyOwnSpotTransfers() {
        long senderIsSpotOne = createTransfer(1L, 2L);
        long senderIsSpotOneToThird = createTransfer(1L, 3L);
        long unrelated = createTransfer(3L, 2L);

        List<Long> managerView = ids(list(manager(), "size=100"));
        assertThat(managerView).as("MANAGER видит все").containsExactlyInAnyOrder(
                senderIsSpotOne, senderIsSpotOneToThird, unrelated);

        List<Long> cashierView = ids(list(cashier(), "size=100"));
        assertThat(cashierView).as("точка 1 — отправитель")
                .containsExactlyInAnyOrder(senderIsSpotOne, senderIsSpotOneToThird)
                .doesNotContain(unrelated);
    }

    // Covers FR-TRF-1: фильтр status (UPPERCASE).
    @Test
    void statusFilterNarrowsResult() {
        long created = createTransfer(1L, 2L);
        long shipped = createTransfer(1L, 2L, 5L);
        api().withToken(manager()).post("/transfers/" + shipped + "/ship", null, 200);

        String manager = manager();
        assertThat(ids(list(manager, "status=IN_TRANSIT&size=100"))).containsExactly(shipped);
        assertThat(ids(list(manager, "status=CREATED&size=100")))
                .containsExactly(created)
                .doesNotContain(shipped);
    }

    // Covers FR-TRF-1: фильтры senderSpotId/recipientSpotId.
    @Test
    void spotFiltersNarrowResult() {
        long toSpotTwo = createTransfer(1L, 2L);
        long toSpotThree = createTransfer(1L, 3L);
        long fromSpotThree = createTransfer(3L, 2L);

        String manager = manager();
        assertThat(ids(list(manager, "senderSpotId=1&size=100")))
                .containsExactlyInAnyOrder(toSpotTwo, toSpotThree);
        assertThat(ids(list(manager, "recipientSpotId=2&size=100")))
                .containsExactlyInAnyOrder(toSpotTwo, fromSpotThree);
        assertThat(ids(list(manager, "senderSpotId=1&recipientSpotId=3&size=100")))
                .containsExactly(toSpotThree);
    }

    // Covers FR-TRF-1 / AC-CROSS-2: сортировка id desc и пагинация.
    @Test
    void transfersAreSortedByIdDescendingAndPaginated() {
        long first = createTransfer(1L, 2L);
        long second = createTransfer(1L, 3L);
        long third = createTransfer(2L, 3L);

        JsonBody page = list(manager(), "size=2&page=0");
        assertThat(ids(page)).as("id desc").containsExactly(third, second);
        assertThat(page.intValue("$.page")).isZero();
        assertThat(page.intValue("$.size")).isEqualTo(2);
        assertThat(((Number) page.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(page.intValue("$.totalPages")).isEqualTo(2);

        assertThat(ids(list(manager(), "size=2&page=1"))).containsExactly(first);
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/transfers?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/transfers?page=-1", 400), "page");
    }

    // Covers §6.1: список перевозок — только EMPLOYEE (включая MANAGER).
    @Test
    void listRequiresEmployeeRole() {
        ProblemAssertions.problem(api().withToken(client()).get("/transfers", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/transfers", 401), 401, "UNAUTHORIZED");
    }

    private JsonBody list(String accessToken, String query) {
        return api().withToken(accessToken).getJson("/transfers?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(transfer -> ((Number) transfer.get("id")).longValue())
                .toList();
    }

    private long createTransfer(long senderSpotId, long recipientSpotId, Long... inventoryIds) {
        Map<String, Object> body = new HashMap<>();
        body.put("senderSpotId", senderSpotId);
        body.put("recipientSpotId", recipientSpotId);
        body.put("price", 1000.0);
        if (inventoryIds != null && inventoryIds.length > 0) {
            body.put("inventoryIds", List.of(inventoryIds));
        }
        return JsonBody.of(api().withToken(manager()).post("/transfers", body, 201)).longValue("$.id");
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
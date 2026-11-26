package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-RNT-3, Module M6 (PLAYBOOK §8.2 Rents, §9/M6).
 *
 * <p>«Мои аренды» — только {@code clientId} из JWT; rent 1 принадлежит client 1, rent 2 — client 3.
 */
class RentMyIT extends AbstractIntegrationTest {

    // Covers FR-RNT-3: только свои аренды (A-3).
    @Test
    void myRentsAreScopedToJwtClient() {
        JsonBody ivan = api().withToken(login(TestTokens.IVAN_EMAIL)).getJson("/rents/my?size=100", 200);
        assertThat(ids(ivan)).containsExactly(1L);
        assertThat(ivan.maps("$.content")).allSatisfy(rent ->
                assertThat(((Number) rent.get("clientId")).longValue()).isEqualTo(TestTokens.IVAN_ID));

        JsonBody client = api().withToken(login(TestTokens.CLIENT_EMAIL)).getJson("/rents/my?size=100", 200);
        assertThat(ids(client)).containsExactly(2L);
        assertThat(client.maps("$.content")).allSatisfy(rent ->
                assertThat(((Number) rent.get("clientId")).longValue()).isEqualTo(TestTokens.CLIENT_ID));
    }

    // Covers FR-RNT-3: фильтр state по вычисленному значению.
    @Test
    void myRentsRespectStateFilter() {
        String ivan = login(TestTokens.IVAN_EMAIL);

        assertThat(ids(api().withToken(ivan).getJson("/rents/my?state=ACTIVE&size=100", 200)))
                .containsExactly(1L);
        assertThat(ids(api().withToken(ivan).getJson("/rents/my?state=OVERDUE&size=100", 200))).isEmpty();
        assertThat(ids(api().withToken(login(TestTokens.CLIENT_EMAIL))
                .getJson("/rents/my?state=OVERDUE&size=100", 200)))
                .as("rent 2 просрочена").containsExactly(2L);
    }

    // Covers AC-CROSS-2: конверт страницы для «моих аренд».
    @Test
    void myRentsArePaginated() {
        JsonBody page = api().withToken(login(TestTokens.IVAN_EMAIL)).getJson("/rents/my?page=0&size=1", 200);

        assertThat(page.maps("$.content")).hasSize(1);
        assertThat(page.intValue("$.page")).isZero();
        assertThat(page.intValue("$.size")).isEqualTo(1);
        assertThat(((Number) page.value("$.totalElements")).longValue()).isEqualTo(1L);
        assertThat(page.intValue("$.totalPages")).isEqualTo(1);
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String client = login(TestTokens.CLIENT_EMAIL);

        ProblemAssertions.validationError(api().withToken(client).get("/rents/my?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(client).get("/rents/my?page=-1", 400), "page");
    }

    // Covers §6.1: «мои аренды» — только CLIENT.
    @Test
    void myRentsAreClientOnly() {
        ProblemAssertions.problem(api().withToken(login(TestTokens.CASHIER_EMAIL)).get("/rents/my", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/rents/my", 401), 401, "UNAUTHORIZED");
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(rent -> ((Number) rent.get("id")).longValue())
                .toList();
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }
}
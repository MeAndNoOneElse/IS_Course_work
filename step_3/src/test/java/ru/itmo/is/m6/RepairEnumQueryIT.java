package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers §8.1 (enum в query — UPPERCASE, OI-11) и §7.2, Module M6.
 */
class RepairEnumQueryIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-4: UPPERCASE-значения status фильтруют заявки.
    @Test
    void uppercaseStatusIsAccepted() {
        String manager = manager();

        assertThat(ids(list(manager, "/repair-requests?status=PENDING&size=100"))).containsExactly(1L);
        assertThat(ids(list(manager, "/repair-requests?status=IN_PROGRESS&size=100"))).isEmpty();

        api().withToken(manager).patch("/repair-requests/1", Map.of("status", "IN_PROGRESS"), 200);

        assertThat(ids(list(manager, "/repair-requests?status=IN_PROGRESS&size=100"))).containsExactly(1L);
        assertThat(ids(list(manager, "/repair-requests?status=PENDING&size=100"))).isEmpty();
    }

    // Covers §7.2: неизвестное значение enum → 400 VALIDATION_ERROR c field=status.
    @Test
    void unknownStatusIsValidationError() {
        ProblemAssertions.validationError(api().withToken(manager())
                .get("/repair-requests?status=bogus", 400), "status");
    }

    /**
     * OI-11: контракт требует UPPERCASE; фиксируется фактическое поведение конвертера.
     */
    @Test
    void lowercaseStatusIsRejectedOrEquivalent() {
        var response = api().withToken(manager()).exchange(HttpMethod.GET,
                "/repair-requests?status=pending&size=100", null, null);

        int status = response.getStatusCode().value();
        assertThat(status)
                .as("OI-11: status=pending → 400 (VALIDATION_ERROR) или 200 (ignore-case); тело: %s",
                        response.getBody())
                .isIn(200, 400);

        if (status == 200) {
            assertThat(ids(JsonBody.of(response))).containsExactly(1L);
        } else {
            ProblemAssertions.problem(response, 400, "VALIDATION_ERROR");
        }
    }

    private JsonBody list(String accessToken, String path) {
        return api().withToken(accessToken).getJson(path, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(request -> ((Number) request.get("id")).longValue())
                .toList();
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
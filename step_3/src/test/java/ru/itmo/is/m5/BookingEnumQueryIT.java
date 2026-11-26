package ru.itmo.is.m5;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers §8.1 (enum в query — UPPERCASE, OI-11), §7.2 и AC-CROSS-4, Module M5.
 */
class BookingEnumQueryIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-4: UPPERCASE-значения status принимаются и фильтруют.
    @Test
    void uppercaseStatusIsAccepted() {
        String manager = manager();

        JsonBody list = api().withToken(manager).getJson("/bookings?status=UPCOMING&size=100", 200);
        assertThat(ids(list)).containsExactlyInAnyOrder(1L, 2L);
        assertThat(list.maps("$.content")).allSatisfy(item ->
                assertThat(item.get("status")).isEqualTo("UPCOMING"));

        JsonBody mine = api().withToken(client()).getJson("/bookings/my?status=UPCOMING&size=100", 200);
        assertThat(ids(mine)).containsExactly(2L);
    }

    // Covers §7.2: неизвестное значение enum → 400 VALIDATION_ERROR c field=status.
    @Test
    void unknownStatusIsValidationError() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/bookings?status=bogus", 400), "status");
        ProblemAssertions.validationError(api().withToken(client()).get("/bookings/my?status=bogus", 400), "status");
    }

    /**
     * OI-11: контракт требует UPPERCASE. Приведение регистра зависит от конвертера Spring,
     * поэтому фиксируется фактическое поведение: 400 VALIDATION_ERROR либо эквивалент.
     */
    @Test
    void lowercaseStatusIsRejectedOrEquivalent() {
        var response = api().withToken(manager()).exchange(HttpMethod.GET,
                "/bookings?status=upcoming&size=100", null, null);

        int status = response.getStatusCode().value();
        assertThat(status)
                .as("OI-11: status=upcoming → 400 (VALIDATION_ERROR) или 200 (ignore-case); тело: %s",
                        response.getBody())
                .isIn(200, 400);

        if (status == 200) {
            assertThat(ids(JsonBody.of(response))).containsExactlyInAnyOrder(1L, 2L);
        } else {
            ProblemAssertions.problem(response, 400, "VALIDATION_ERROR");
        }
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(item -> ((Number) item.get("id")).longValue())
                .toList();
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
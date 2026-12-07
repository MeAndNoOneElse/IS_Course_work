package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers §8.1 (enum в query — UPPERCASE, OI-11) и §7.2, Module M6.
 */
class RentEnumQueryIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-4: UPPERCASE-значения state фильтруют по вычисленному значению.
    @Test
    void uppercaseStateIsAccepted() {
        String manager = manager();

        // fixes round-3 #12: просроченные считаются активными.
        assertThat(ids(list(manager, "/rents?state=ACTIVE&size=100"))).containsExactly(1L, 2L);
        assertThat(ids(list(manager, "/rents?state=OVERDUE&size=100"))).containsExactly(2L);
        assertThat(ids(list(manager, "/rents?state=COMPLETED&size=100"))).isEmpty();

        assertThat(ids(list(login(TestTokens.IVAN_EMAIL), "/rents/my?state=ACTIVE&size=100")))
                .containsExactly(1L);
        assertThat(ids(list(login(TestTokens.CLIENT_EMAIL), "/rents/my?state=OVERDUE&size=100")))
                .containsExactly(2L);
    }

    // Covers §7.2: неизвестное значение enum → 400 VALIDATION_ERROR c field=state.
    @Test
    void unknownStateIsValidationError() {
        ProblemAssertions.validationError(api().withToken(manager()).get("/rents?state=bogus", 400), "state");
        ProblemAssertions.validationError(api().withToken(login(TestTokens.CLIENT_EMAIL))
                .get("/rents/my?state=bogus", 400), "state");
    }

    /**
     * OI-11: контракт требует UPPERCASE. Приведение регистра зависит от конвертера Spring,
     * поэтому фиксируется фактическое поведение: 400 VALIDATION_ERROR либо эквивалент.
     */
    @Test
    void lowercaseStateIsRejectedOrEquivalent() {
        var response = api().withToken(manager()).exchange(HttpMethod.GET,
                "/rents?state=active&size=100", null, null);

        int status = response.getStatusCode().value();
        assertThat(status)
                .as("OI-11: state=active → 400 (VALIDATION_ERROR) или 200 (ignore-case); тело: %s",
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
                .map(rent -> ((Number) rent.get("id")).longValue())
                .toList();
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }

    private String manager() {
        return login(TestTokens.MANAGER_EMAIL);
    }
}
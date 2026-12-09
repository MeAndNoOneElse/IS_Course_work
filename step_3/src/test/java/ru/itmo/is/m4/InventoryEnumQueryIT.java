package ru.itmo.is.m4;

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
 * Covers §8.1 (enum в query — UPPERCASE, OI-11) и §7.2 (неизвестный enum → 400), Module M4.
 */
class InventoryEnumQueryIT extends AbstractIntegrationTest {

    // Covers §8.1: UPPERCASE-значения из белого списка принимаются.
    @Test
    void uppercaseEnumValuesAreAccepted() {
        String manager = manager();

        assertThat(ids(list(manager, "/inventory?state=AVAILABLE&size=100"))).containsExactly(5L);
        assertThat(ids(list(manager, "/inventory?state=NEEDS_REPAIR&size=100"))).containsExactly(4L);

        List<Map<String, Object>> goodItems = list(manager, "/inventory?condition=GOOD&size=100")
                .maps("$.content");
        assertThat(ids(goodItems)).containsExactlyInAnyOrder(1L, 2L, 3L, 5L, 6L);
        assertThat(goodItems).allSatisfy(item -> assertThat(item.get("condition")).isEqualTo("GOOD"));
    }

    // Covers AC-CROSS-4 / §7.2: неизвестное значение enum → 400 VALIDATION_ERROR.
    @Test
    void unknownEnumValueIsValidationError() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/inventory?state=BOGUS", 400), "state");
        ProblemAssertions.validationError(api().withToken(manager).get("/inventory?condition=BOGUS", 400), "condition");
    }

    /**
     * OI-11: контракт требует UPPERCASE. Приведение регистра зависит от конвертера Spring,
     * поэтому фиксируется фактическое поведение: lowercase либо отклоняется (400
     * VALIDATION_ERROR), либо эквивалентен UPPERCASE (200 и тот же набор).
     */
    @Test
    void lowercaseEnumValueIsRejectedOrEquivalent() {
        String manager = manager();

        var response = api().withToken(manager).exchange(HttpMethod.GET,
                "/inventory?state=available&size=100", null, null);

        int status = response.getStatusCode().value();
        assertThat(status)
                .as("OI-11: state=available → 400 (VALIDATION_ERROR) или 200 (ignore-case); тело: %s",
                        response.getBody())
                .isIn(200, 400);

        if (status == 200) {
            assertThat(ids(JsonBody.of(response).maps("$.content"))).containsExactly(5L);
        } else {
            ProblemAssertions.problem(response, 400, "VALIDATION_ERROR");
        }
    }

    private JsonBody list(String accessToken, String path) {
        return JsonBody.of(api().withToken(accessToken).exchange(HttpMethod.GET, path, null, 200));
    }

    private static List<Long> ids(JsonBody body) {
        return ids(body.maps("$.content"));
    }

    private static List<Long> ids(List<Map<String, Object>> content) {
        return content.stream()
                .map(item -> ((Number) item.get("id")).longValue())
                .toList();
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
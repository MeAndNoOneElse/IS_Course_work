package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-2 (пагинация) для {@code GET /rents} и {@code GET /rents/my}, Module M6.
 */
class RentPaginationIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();
        String client = client();

        ProblemAssertions.validationError(api().withToken(manager).get("/rents?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/rents?page=-1", 400), "page");
        ProblemAssertions.validationError(api().withToken(client).get("/rents/my?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(client).get("/rents/my?page=-1", 400), "page");
    }

    // Covers AC-CROSS-2: конверт PageResponse и метаданные.
    @Test
    void pageMetadataMatchesRequestedPage() {
        JsonBody first = api().withToken(manager()).getJson("/rents?page=0&size=1", 200);
        assertThat(first.maps("$.content")).hasSize(1);
        assertThat(first.intValue("$.page")).isZero();
        assertThat(first.intValue("$.size")).isEqualTo(1);
        assertThat(((Number) first.value("$.totalElements")).longValue()).isEqualTo(2L);
        assertThat(first.intValue("$.totalPages")).isEqualTo(2);

        JsonBody second = api().withToken(manager()).getJson("/rents?page=1&size=1", 200);
        assertThat(second.maps("$.content")).hasSize(1);
        assertThat(second.intValue("$.page")).isEqualTo(1);
        assertThat(first.maps("$.content").get(0).get("id"))
                .as("страницы не пересекаются")
                .isNotEqualTo(second.maps("$.content").get(0).get("id"));
    }

    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
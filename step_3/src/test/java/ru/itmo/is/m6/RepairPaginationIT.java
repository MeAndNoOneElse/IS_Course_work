package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-2 (пагинация) для {@code GET /repair-requests}, Module M6.
 */
class RepairPaginationIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/repair-requests?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/repair-requests?page=-1", 400), "page");
    }

    // Covers AC-CROSS-2: конверт PageResponse и метаданные.
    @Test
    void pageMetadataMatchesRequestedPage() {
        JsonBody base = api().withToken(manager()).getJson("/repair-requests?page=0&size=1", 200);
        assertThat(base.maps("$.content")).hasSize(1);
        assertThat(base.intValue("$.page")).isZero();
        assertThat(base.intValue("$.size")).isEqualTo(1);
        assertThat(((Number) base.value("$.totalElements")).longValue()).isEqualTo(1L);
        assertThat(base.intValue("$.totalPages")).isEqualTo(1);

        api().withToken(cashier()).post("/inventory/5/damage", Map.of("description", "Трещина"), 201);

        JsonBody withTwo = api().withToken(manager()).getJson("/repair-requests?page=0&size=1", 200);
        assertThat(((Number) withTwo.value("$.totalElements")).longValue()).isEqualTo(2L);
        assertThat(withTwo.intValue("$.totalPages")).isEqualTo(2);
        assertThat(api().withToken(manager()).getJson("/repair-requests?page=1&size=1", 200)
                .maps("$.content")).hasSize(1);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
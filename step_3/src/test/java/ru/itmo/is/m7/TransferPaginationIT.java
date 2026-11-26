package ru.itmo.is.m7;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers AC-CROSS-2 (пагинация) для {@code GET /transfers}, Module M7.
 */
class TransferPaginationIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-2: пустой список отдаёт нулевые метаданные, а не 404.
    @Test
    void emptyListHasZeroMetadata() {
        JsonBody body = api().withToken(manager()).getJson("/transfers?size=100", 200);

        assertThat(body.list("$.content")).isEmpty();
        assertThat(body.intValue("$.page")).isZero();
        assertThat(body.intValue("$.size")).isEqualTo(100);
        assertThat(((Number) body.value("$.totalElements")).longValue()).isZero();
        assertThat(body.intValue("$.totalPages")).isZero();
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/transfers?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/transfers?page=-1", 400), "page");
    }

    // Covers AC-CROSS-2: size=100 — верхняя допустимая граница.
    @Test
    void maximumPageSizeIsAccepted() {
        Map<String, Object> body = new HashMap<>();
        body.put("senderSpotId", 1L);
        body.put("recipientSpotId", 2L);
        body.put("price", 100.0);
        api().withToken(manager()).post("/transfers", body, 201);

        JsonBody page = api().withToken(manager()).getJson("/transfers?size=100", 200);

        assertThat(page.maps("$.content")).hasSize(1);
        assertThat(page.intValue("$.size")).isEqualTo(100);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
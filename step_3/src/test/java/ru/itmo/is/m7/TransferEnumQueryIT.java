package ru.itmo.is.m7;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers §8.1 (enum в query — UPPERCASE, OI-11) и §7.2, Module M7.
 */
class TransferEnumQueryIT extends AbstractIntegrationTest {

    // Covers AC-CROSS-4: UPPERCASE-значения status фильтруют перевозки.
    @Test
    void uppercaseStatusIsAccepted() {
        long created = createTransfer(1L, 2L, null);
        long shipped = createTransfer(1L, 2L, 5L);
        api().withToken(manager()).post("/transfers/" + shipped + "/ship", null, 200);

        String manager = manager();
        assertThat(ids(list(manager, "status=CREATED&size=100"))).containsExactly(created);
        assertThat(ids(list(manager, "status=IN_TRANSIT&size=100"))).containsExactly(shipped);
        assertThat(ids(list(manager, "status=DELIVERED&size=100"))).isEmpty();
    }

    // Covers §7.2: неизвестное значение enum → 400 VALIDATION_ERROR c field=status.
    @Test
    void unknownStatusIsValidationError() {
        ProblemAssertions.validationError(api().withToken(manager()).get("/transfers?status=bogus", 400),
                "status");
    }

    /**
     * OI-11: контракт требует UPPERCASE; фиксируется фактическое поведение конвертера.
     */
    @Test
    void lowercaseStatusIsRejectedOrEquivalent() {
        createTransfer(1L, 2L, null);

        var response = api().withToken(manager()).exchange(HttpMethod.GET,
                "/transfers?status=created&size=100", null, null);

        int status = response.getStatusCode().value();
        assertThat(status)
                .as("OI-11: status=created → 400 (VALIDATION_ERROR) или 200 (ignore-case); тело: %s",
                        response.getBody())
                .isIn(200, 400);

        if (status == 200) {
            assertThat(ids(JsonBody.of(response))).hasSize(1);
        } else {
            ProblemAssertions.problem(response, 400, "VALIDATION_ERROR");
        }
    }

    private static Map<String, Object> items(Long inventoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("inventoryIds", List.of(inventoryId));
        return body;
    }

    private JsonBody list(String accessToken, String query) {
        return api().withToken(accessToken).getJson("/transfers?" + query, 200);
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(transfer -> ((Number) transfer.get("id")).longValue())
                .toList();
    }

    private long createTransfer(long senderSpotId, long recipientSpotId, Long inventoryId) {
        Map<String, Object> body = new HashMap<>();
        body.put("senderSpotId", senderSpotId);
        body.put("recipientSpotId", recipientSpotId);
        body.put("price", 1000.0);
        if (inventoryId != null) {
            body.put("inventoryIds", List.of(inventoryId));
        }
        return JsonBody.of(api().withToken(manager()).post("/transfers", body, 201)).longValue("$.id");
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
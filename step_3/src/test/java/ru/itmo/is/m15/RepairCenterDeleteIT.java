package ru.itmo.is.m15;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CAT-13, PLAYBOOK §19.5 (D-P2-08), §20 M15 (критерий 2), OI-P2-6, Module M15.
 *
 * <p>{@code DELETE}: неиспользуемый пункт → 204; пункт, на который ссылается
 * {@code RepairRequest.RepairCenterID} (seed: заявка 1 → пункт 1) → {@code 409 ENTITY_IN_USE},
 * хотя FK в схеме {@code ON DELETE SET NULL}.
 */
class RepairCenterDeleteIT extends AbstractIntegrationTest {

    // Covers FR-CAT-13: удаление неиспользуемого пункта → 204, повтор → 404.
    @Test
    void deletesUnusedRepairCenter() {
        long id = JsonBody.of(api().withToken(manager())
                .post("/repair-centers", Map.of("address", "Временный склад, 9"), 201)).longValue("$.id");

        api().withToken(manager()).delete("/repair-centers/" + id, 204);

        assertThat(count("SELECT COUNT(*) FROM repaircenter WHERE id = ?", id)).isZero();
        ProblemAssertions.problem(api().withToken(manager()).delete("/repair-centers/" + id, 404),
                404, "NOT_FOUND");
    }

    // Covers D-P2-08 / OI-P2-6: пункт используется заявкой → 409 ENTITY_IN_USE, не удаляется.
    @Test
    void deleteUsedRepairCenterIsConflict() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/repair-centers/1", 409),
                409, "ENTITY_IN_USE");

        assertThat(count("SELECT COUNT(*) FROM repaircenter WHERE id = 1")).isEqualTo(1L);
        assertThat(jdbc().queryForObject(
                "SELECT repaircenterid FROM repairrequest WHERE id = 1", Long.class))
                .as("заявка не обнулена").isEqualTo(1L);
    }

    // Covers FR-CAT-13: несуществующий пункт → 404 NOT_FOUND.
    @Test
    void deleteUnknownRepairCenterIsNotFound() {
        ProblemAssertions.problem(api().withToken(manager()).delete("/repair-centers/999999", 404),
                404, "NOT_FOUND");
    }

    // Covers §6.1: DELETE — только MANAGER.
    @Test
    void deleteIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).delete("/repair-centers/1", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).delete("/repair-centers/1", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().delete("/repair-centers/1", 401), 401, "UNAUTHORIZED");

        assertThat(count("SELECT COUNT(*) FROM repaircenter WHERE id = 1")).isEqualTo(1L);
    }

    private long count(String sql, Object... args) {
        Long value = jdbc().queryForObject(sql, Long.class, args);
        return value == null ? 0L : value;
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
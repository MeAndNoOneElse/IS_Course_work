package ru.itmo.is.m14;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-CLI-2, PLAYBOOK §19.3, Module M14.
 */
class ClientGetIT extends AbstractIntegrationTest {

    // Covers FR-CLI-2: карточка клиента без пароля/хэша.
    @Test
    void managerReadsClient() {
        JsonBody client = api().withToken(manager()).getJson("/clients/2", 200);

        assertThat(client.longValue("$.id")).isEqualTo(2L);
        assertThat(client.text("$.name")).isEqualTo("Анна Смирнова");
        assertThat(client.text("$.email")).isEqualTo("anna.s@example.com");
        assertThat(client.raw()).as("NFR-6").doesNotContain("$2").doesNotContain("psswrd");
    }

    // Covers FR-CLI-2: несуществующий клиент → 404 NOT_FOUND.
    @Test
    void unknownClientIsNotFound() {
        var response = api().withToken(manager()).get("/clients/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/clients/999999");
    }

    // Covers §19.3 / §6.1: карточка — только MANAGER.
    @Test
    void getIsManagerOnly() {
        ProblemAssertions.problem(api().withToken(cashier()).get("/clients/1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/clients/1", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/clients/1", 401), 401, "UNAUTHORIZED");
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
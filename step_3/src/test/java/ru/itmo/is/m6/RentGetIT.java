package ru.itmo.is.m6;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-RNT-4, Module M6 (PLAYBOOK §8.2 Rents, §8.4).
 */
class RentGetIT extends AbstractIntegrationTest {

    // Covers FR-RNT-4 / §8.4: клиент читает свою аренду.
    @Test
    void clientReadsOwnRent() {
        JsonBody rent = api().withToken(login(TestTokens.IVAN_EMAIL)).getJson("/rents/1", 200);

        assertThat(rent.longValue("$.id")).isEqualTo(1L);
        assertThat(rent.longValue("$.clientId")).isEqualTo(TestTokens.IVAN_ID);
        assertThat(rent.text("$.clientName")).isEqualTo("Иван Иванов");
        assertThat(rent.longValue("$.inventoryId")).isEqualTo(1L);
        assertThat(rent.text("$.typeName")).isEqualTo("Сноуборд жесткий");
        assertThat(rent.doubleValue("$.size")).isEqualTo(155.0);
        assertThat(rent.longValue("$.employeeId")).isEqualTo(TestTokens.CASHIER_ID);
        assertThat(rent.text("$.employeeName")).isEqualTo("Петр Васильев");
        assertThat(rent.longValue("$.spotId")).isEqualTo(1L);
        assertThat(rent.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
        assertThat(rent.intValue("$.durationHours")).isEqualTo(4);
        assertThat(rent.text("$.state")).isEqualTo("ACTIVE");

        LocalDateTime startAt = LocalDateTime.parse(rent.text("$.startAt"));
        assertThat(LocalDateTime.parse(rent.text("$.dueAt"))).isEqualTo(startAt.plusHours(4));
    }

    // Covers FR-RNT-4: чужая аренда под клиентом → 403 FORBIDDEN.
    @Test
    void clientCannotReadForeignRent() {
        ProblemAssertions.problem(api().withToken(client()).get("/rents/1", 403), 403, "FORBIDDEN");
    }

    // Covers FR-RNT-4: сотрудник читает аренду своей точки.
    @Test
    void employeeReadsRentOnOwnSpot() {
        JsonBody rent = api().withToken(cashier()).getJson("/rents/2", 200);

        assertThat(rent.longValue("$.id")).isEqualTo(2L);
        assertThat(rent.longValue("$.inventoryId")).isEqualTo(6L);
        assertThat(rent.text("$.typeName")).isEqualTo("Лыжи горные");
        assertThat(rent.longValue("$.spotId")).isEqualTo(1L);
        assertThat(rent.text("$.state")).isEqualTo("OVERDUE");
    }

    // Covers FR-RNT-4: аренда другой точки → 403 (сотрудник) и 200 (менеджер).
    @Test
    void employeeCannotReadForeignSpotRentButManagerCan() {
        long rentId = jdbc().queryForObject(
                "INSERT INTO rent (clientid, inventoryid, employeeid, spotid, duration, state, startat) "
                        + "VALUES (?, 3, ?, 2, INTERVAL '4 hours', 'active', LOCALTIMESTAMP - INTERVAL '1 hour') "
                        + "RETURNING id", Long.class, TestTokens.ANNA_ID, TestTokens.CASHIER_ID);

        ProblemAssertions.problem(api().withToken(cashier()).get("/rents/" + rentId, 403), 403, "FORBIDDEN");

        JsonBody managerView = api().withToken(manager()).getJson("/rents/" + rentId, 200);
        assertThat(managerView.longValue("$.spotId")).isEqualTo(2L);
        assertThat(managerView.text("$.spotAddress")).isEqualTo("ул. Снежная, 42 (Курорт Бета)");
    }

    // Covers FR-RNT-4: несуществующая аренда → 404 NOT_FOUND.
    @Test
    void unknownRentIsNotFound() {
        var response = api().withToken(manager()).get("/rents/999999", 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.instance")).isEqualTo("/api/rents/999999");
    }

    // Covers §6.1: карточка аренды требует аутентификации.
    @Test
    void readingRequiresAuthentication() {
        ProblemAssertions.problem(api().get("/rents/1", 401), 401, "UNAUTHORIZED");
    }

    private String client() {
        return login(TestTokens.CLIENT_EMAIL);
    }

    private String cashier() {
        return login(TestTokens.CASHIER_EMAIL);
    }

    private String manager() {
        return login(TestTokens.MANAGER_EMAIL);
    }

    private String login(String email) {
        return api().login(email, TestTokens.PASSWORD);
    }
}
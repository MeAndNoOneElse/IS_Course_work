package ru.itmo.is.m11;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-NTF-4, PLAYBOOK §14.7 (read-all), §15 M11 (критерий 4), Module M11.
 *
 * <p>Заменяет удалённый P0-тест {@code m7/NotificationScopeIT#p1OperationsDoNotChangeNotificationState}
 * (P1-01/§16.5) с инверсией смысла: {@code read-all} теперь меняет состояние — но только для
 * непрочитанных {@code AddressTo} текущего сотрудника.
 */
class NotificationReadAllIT extends AbstractIntegrationTest {

    // Covers FR-NTF-4: все непрочитанные адресаты текущего сотрудника помечаются прочитанными.
    @Test
    void readAllMarksAllUnreadOfCurrentEmployee() {
        long second = insertNotificationFor(2L, "Второе уведомление", "-1 hour");

        api().withToken(manager()).post("/notifications/read-all", null, 204);

        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 2 AND isread = FALSE")).isZero();
        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 2 AND readat IS NOT NULL"))
                .isEqualTo(2L);
        assertThat(api().withToken(manager()).getJson("/notifications/unread-count", 200)
                .longValue("$.count")).isZero();
        assertThat(api().withToken(manager()).getJson("/notifications?unreadOnly=true&size=100", 200)
                .maps("$.content")).isEmpty();
        assertThat(ids(api().withToken(manager()).getJson("/notifications?size=100", 200)))
                .as("уведомления остаются в списке прочитанными")
                .containsExactlyInAnyOrder(1L, second);
    }

    // Covers FR-NTF-4: чужие AddressTo не меняются (только текущий сотрудник).
    @Test
    void readAllDoesNotAffectOtherEmployees() {
        insertNotificationFor(1L, "Для кассира", "-30 minutes");
        insertNotificationFor(3L, "Для техника", "-20 minutes");

        api().withToken(manager()).post("/notifications/read-all", null, 204);

        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 2 AND isread = TRUE"))
                .as("менеджер прочитал своё").isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 1 AND isread = FALSE"))
                .as("кассир не затронут").isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 3 AND isread = FALSE"))
                .as("техник не затронут").isEqualTo(1L);

        assertThat(api().withToken(cashier()).getJson("/notifications/unread-count", 200)
                .longValue("$.count")).isEqualTo(1L);
        assertThat(api().withToken(cashier()).getJson("/notifications?unreadOnly=true&size=100", 200)
                .maps("$.content")).hasSize(1);
    }

    // Covers FR-NTF-4: идемпотентность — повтор не меняет ReadAt.
    @Test
    void readAllIsIdempotent() {
        String manager = manager();

        api().withToken(manager).post("/notifications/read-all", null, 204);
        String firstReadAt = text(
                "SELECT readat::text FROM addressto WHERE employeeid = 2 AND notificationid = 1");
        assertThat(firstReadAt).isNotNull();

        api().withToken(manager).post("/notifications/read-all", null, 204);
        String secondReadAt = text(
                "SELECT readat::text FROM addressto WHERE employeeid = 2 AND notificationid = 1");

        assertThat(secondReadAt).as("повторный read-all не меняет ReadAt").isEqualTo(firstReadAt);
    }

    // Covers FR-NTF-4: 0 непрочитанных → 204 без изменений.
    @Test
    void readAllWithoutUnreadIsNoOp() {
        String cashier = cashier();

        api().withToken(cashier).post("/notifications/read-all", null, 204);

        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 1")).isZero();
    }

    // Covers AC-NTF-3 / §6.1: read-all доступен только сотрудникам.
    @Test
    void readAllIsEmployeeOnly() {
        ProblemAssertions.problem(api().withToken(client()).post("/notifications/read-all", null, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/notifications/read-all", null, 401),
                401, "UNAUTHORIZED");
    }

    private long insertNotificationFor(long employeeId, String message, String createdAtOffset) {
        long notificationId = jdbc().queryForObject(
                "INSERT INTO notification (message, createdat) "
                        + "VALUES (?, LOCALTIMESTAMP + CAST(? AS interval)) RETURNING id",
                Long.class, message, createdAtOffset);
        jdbc().update("INSERT INTO addressto (employeeid, notificationid, isread, readat) "
                + "VALUES (?, ?, FALSE, NULL)", employeeId, notificationId);
        return notificationId;
    }

    private static List<Long> ids(ru.itmo.is.support.JsonBody body) {
        return body.maps("$.content").stream()
                .map(notification -> ((Number) notification.get("id")).longValue())
                .toList();
    }

    private String text(String sql, Object... args) {
        return jdbc().queryForObject(sql, String.class, args);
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
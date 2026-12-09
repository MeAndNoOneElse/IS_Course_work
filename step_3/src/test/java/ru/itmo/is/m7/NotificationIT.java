package ru.itmo.is.m7;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-NTF-1…3, AC-NTF-1…3, Module M7 (PLAYBOOK §8.2 Notifications, §8.4, §9/M7, §5.5).
 *
 * <p>Фикстура: notification 1 адресовано сотруднику 2 (manager), {@code IsRead = false};
 * у остальных сотрудников строк {@code AddressTo} нет.
 */
class NotificationIT extends AbstractIntegrationTest {


    // Covers AC-NTF-1: менеджер видит адресованное ему уведомление.
    @Test
    void managerSeesAddressedNotification() {
        JsonBody body = api().withToken(manager()).getJson("/notifications?size=100", 200);

        List<Map<String, Object>> content = body.maps("$.content");
        assertThat(content).hasSize(1);

        Map<String, Object> notification = content.get(0);
        assertThat(((Number) notification.get("id")).longValue()).isEqualTo(1L);
        assertThat(notification.get("message")).isEqualTo("Проверьте заявку на ремонт инвентаря #4");
        assertThat(notification.get("createdAt")).isNotNull();
        assertThat(notification.get("isRead")).isEqualTo(Boolean.FALSE);
        assertThat(notification.get("readAt")).isNull();
        assertThat(notification.keySet()).contains("id", "message", "createdAt", "isRead", "readAt");
        assertThat(body.raw()).contains("\"isRead\":false");
        assertThat(body.raw()).contains("\"readAt\":null");

        assertThat(body.intValue("$.page")).isZero();
        assertThat(((Number) body.value("$.totalElements")).longValue()).isEqualTo(1L);
        assertThat(body.intValue("$.totalPages")).isEqualTo(1);
    }

    // Covers AC-NTF-1: unreadOnly фильтрует по AddressTo.IsRead.
    @Test
    void unreadOnlyFiltersReadNotifications() {
        String manager = manager();

        assertThat(ids(api().withToken(manager).getJson("/notifications?unreadOnly=true&size=100", 200)))
                .containsExactly(1L);

        api().withToken(manager).post("/notifications/1/read", null, 204);

        assertThat(ids(api().withToken(manager).getJson("/notifications?unreadOnly=true&size=100", 200)))
                .as("после прочтения unreadOnly=true пуст")
                .isEmpty();
        assertThat(ids(api().withToken(manager).getJson("/notifications?unreadOnly=false&size=100", 200)))
                .containsExactly(1L);
    }

    // Covers AC-NTF-1: другому сотруднику уведомление не показывается (нет AddressTo).
    @Test
    void cashierHasNoNotifications() {
        String cashier = cashier();

        JsonBody list = api().withToken(cashier).getJson("/notifications?size=100", 200);
        assertThat(list.list("$.content")).isEmpty();
        assertThat(((Number) list.value("$.totalElements")).longValue()).isZero();

        assertThat(api().withToken(cashier).getJson("/notifications/unread-count", 200)
                .longValue("$.count")).isZero();
    }

    // Covers AC-NTF-3: уведомления недоступны клиенту.
    @Test
    void notificationsAreEmployeeOnly() {
        ProblemAssertions.problem(api().withToken(client()).get("/notifications", 403), 403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).get("/notifications/unread-count", 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().get("/notifications", 401), 401, "UNAUTHORIZED");
        ProblemAssertions.problem(api().get("/notifications/unread-count", 401), 401, "UNAUTHORIZED");
    }

    // Covers AC-NTF-1/2: счётчик непрочитанных уменьшается после чтения.
    @Test
    void unreadCountReflectsReadState() {
        String manager = manager();

        assertThat(api().withToken(manager).getJson("/notifications/unread-count", 200)
                .longValue("$.count")).isEqualTo(1L);

        api().withToken(manager).post("/notifications/1/read", null, 204);

        assertThat(api().withToken(manager).getJson("/notifications/unread-count", 200)
                .longValue("$.count")).isZero();
        assertThat(jdbc().queryForObject(
                "SELECT isread FROM addressto WHERE employeeid = 2 AND notificationid = 1", Boolean.class))
                .as("AC-NTF-2: IsRead = true")
                .isTrue();
        assertThat(jdbc().queryForObject(
                "SELECT readat IS NOT NULL FROM addressto WHERE employeeid = 2 AND notificationid = 1",
                Boolean.class)).isTrue();
    }

    // Covers AC-NTF-2: read идемпотентен и не меняет ReadAt повторно.
    @Test
    void markReadIsIdempotent() {
        String manager = manager();

        api().withToken(manager).post("/notifications/1/read", null, 204);

        JsonBody firstRead = api().withToken(manager).getJson("/notifications?size=100", 200);
        Map<String, Object> notification = firstRead.maps("$.content").get(0);
        assertThat(notification.get("isRead")).isEqualTo(Boolean.TRUE);
        String firstReadAt = String.valueOf(notification.get("readAt"));
        assertThat(LocalDateTime.parse(firstReadAt)).isNotNull();

        api().withToken(manager).post("/notifications/1/read", null, 204);

        JsonBody secondRead = api().withToken(manager).getJson("/notifications?size=100", 200);
        assertThat(String.valueOf(secondRead.maps("$.content").get(0).get("readAt")))
                .as("AC-NTF-2: повторный read не меняет ReadAt")
                .isEqualTo(firstReadAt);
    }

    // Covers FR-NTF-3: чужая/несуществующая запись → 404.
    @Test
    void markingForeignNotificationIsNotFound() {
        ProblemAssertions.problem(api().withToken(cashier()).post("/notifications/1/read", null, 404),
                404, "NOT_FOUND");
        ProblemAssertions.problem(api().withToken(manager()).post("/notifications/999999/read", null, 404),
                404, "NOT_FOUND");
    }

    // Covers FR-NTF-1: сортировка createdAt desc и пагинация.
    @Test
    void notificationsAreSortedAndPaginated() {
        long past = insertNotification("Прошлое уведомление", "-1 hour");
        long future = insertNotification("Будущее уведомление", "+1 hour");

        JsonBody body = api().withToken(manager()).getJson("/notifications?size=100", 200);
        assertThat(ids(body)).as("createdAt desc").containsExactly(future, 1L, past);

        JsonBody page = api().withToken(manager()).getJson("/notifications?page=0&size=2", 200);
        assertThat(page.maps("$.content")).hasSize(2);
        assertThat(page.intValue("$.page")).isZero();
        assertThat(page.intValue("$.size")).isEqualTo(2);
        assertThat(((Number) page.value("$.totalElements")).longValue()).isEqualTo(3L);
        assertThat(page.intValue("$.totalPages")).isEqualTo(2);
    }

    // Covers AC-CROSS-2: size/page вне диапазона → 400 VALIDATION_ERROR.
    @Test
    void invalidPageOrSizeIsRejected() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager).get("/notifications?size=101", 400), "size");
        ProblemAssertions.validationError(api().withToken(manager).get("/notifications?page=-1", 400), "page");
    }

    private long insertNotification(String message, String createdAtOffset) {
        long notificationId = jdbc().queryForObject(
                "INSERT INTO notification (message, createdat) "
                        + "VALUES (?, LOCALTIMESTAMP + CAST(? AS interval)) RETURNING id",
                Long.class, message, createdAtOffset);
        jdbc().update("INSERT INTO addressto (employeeid, notificationid, isread, readat) "
                + "VALUES (2, ?, FALSE, NULL)", notificationId);
        return notificationId;
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(notification -> ((Number) notification.get("id")).longValue())
                .toList();
    }


    private String client() {
        return api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
    }

    private String cashier() {
        return api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
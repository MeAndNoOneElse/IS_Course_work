package ru.itmo.is.m11;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.ProblemAssertions;
import ru.itmo.is.support.TestTokens;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-NTF-5, PLAYBOOK §14.7 (create), §15 M11 (критерий 5), OI-P1-6, Module M11.
 *
 * <p>{@code POST /notifications}: создаётся {@code Notification} + {@code AddressTo} на каждого
 * получателя; {@code createdAt} приходит из DEFAULT (нужен {@code refresh} после
 * {@code saveAndFlush}); ответ — {@code isRead=false}, {@code readAt=null} («никем не прочитано»).
 */
class NotificationCreateIT extends AbstractIntegrationTest {

    // Covers FR-NTF-5 / OI-P1-6: 201, адресаты, createdAt, isRead=false, readAt=null.
    @Test
    void managerCreatesNotificationForEmployees() {
        var response = api().withToken(manager()).post("/notifications",
                request("Подготовьте инвентарь к перевозке", 1L, 3L), 201);

        JsonBody notification = JsonBody.of(response);
        long notificationId = notification.longValue("$.id");
        assertThat(notificationId).isPositive();
        assertThat(notification.text("$.message")).isEqualTo("Подготовьте инвентарь к перевозке");
        assertThat(notification.text("$.createdAt")).as("createdAt после refresh").isNotNull();
        assertThat(LocalDateTime.parse(notification.text("$.createdAt"))).isNotNull();
        assertThat(notification.text("$.createdAt")).doesNotEndWith("Z");
        assertThat(notification.bool("$.isRead")).as("OI-P1-6: isRead=false").isFalse();
        assertThat(notification.value("$.readAt")).isNull();
        assertThat(notification.raw()).contains("\"isRead\":false").contains("\"readAt\":null");

        assertThat(count("SELECT COUNT(*) FROM notification WHERE id = ?", notificationId)).isEqualTo(1L);
        assertThat(count("SELECT COUNT(*) FROM addressto WHERE notificationid = ?", notificationId))
                .as("AddressTo на каждого получателя").isEqualTo(2L);
        assertThat(count("SELECT COUNT(*) FROM addressto WHERE notificationid = ? "
                + "AND isread = FALSE AND readat IS NULL", notificationId)).isEqualTo(2L);

        assertThat(ids(api().withToken(cashier()).getJson("/notifications?size=100", 200)))
                .as("кассир — получатель").contains(notificationId);
        assertThat(ids(api().withToken(technician()).getJson("/notifications?size=100", 200)))
                .as("техник — получатель").contains(notificationId);
        assertThat(ids(api().withToken(manager()).getJson("/notifications?size=100", 200)))
                .as("менеджер не в списке получателей").doesNotContain(notificationId);
    }

    // Covers FR-NTF-5: созданное уведомление увеличивает unread-count получателя.
    @Test
    void recipientSeesNotificationAsUnread() {
        long before = api().withToken(manager()).getJson("/notifications/unread-count", 200)
                .longValue("$.count");

        long notificationId = create("Напоминание", 2L);

        assertThat(api().withToken(manager()).getJson("/notifications/unread-count", 200)
                .longValue("$.count")).isEqualTo(before + 1);
        assertThat(ids(api().withToken(manager()).getJson("/notifications?unreadOnly=true&size=100", 200)))
                .contains(notificationId);
    }

    // Covers §14.7 / P1-04: валидация тела → 400 + errors[] (field).
    @Test
    void createValidation() {
        String manager = manager();

        ProblemAssertions.validationError(api().withToken(manager)
                .post("/notifications", request("Текст"), 400), "employeeIds");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/notifications", request("Текст", 1L, 1L), 400), "employeeIds");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/notifications", request("", 1L), 400), "message");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/notifications", request("   ", 1L), 400), "message");

        Map<String, Object> withoutMessage = new HashMap<>();
        withoutMessage.put("employeeIds", List.of(1L));
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/notifications", withoutMessage, 400), "message");

        Map<String, Object> withNullId = new HashMap<>();
        List<Long> employeeIds = new ArrayList<>();
        employeeIds.add(1L);
        employeeIds.add(null);
        withNullId.put("employeeIds", employeeIds);
        withNullId.put("message", "Текст");
        ProblemAssertions.validationError(api().withToken(manager)
                .post("/notifications", withNullId, 400));

        assertThat(count("SELECT COUNT(*) FROM notification WHERE message IN ('', '   ', 'Текст')")).isZero();
    }

    // Covers §14.7: несуществующий сотрудник → 404 (detail содержит id), ничего не создаётся.
    @Test
    void unknownEmployeeIsNotFound() {
        var response = api().withToken(manager())
                .post("/notifications", request("Некому", 1L, 999999L), 404);

        JsonBody body = ProblemAssertions.problem(response, 404, "NOT_FOUND");
        assertThat(body.text("$.detail")).as("detail содержит отсутствующие id").contains("999999");
        assertThat(count("SELECT COUNT(*) FROM notification WHERE message = 'Некому'")).isZero();
        assertThat(count("SELECT COUNT(*) FROM addressto WHERE employeeid = 1 AND notificationid > 1")).isZero();
    }

    // Covers §6.1: создание уведомлений — только MANAGER.
    @Test
    void createIsManagerOnly() {
        Map<String, Object> body = request("Текст", 1L);

        ProblemAssertions.problem(api().withToken(cashier()).post("/notifications", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().withToken(client()).post("/notifications", body, 403),
                403, "FORBIDDEN");
        ProblemAssertions.problem(api().post("/notifications", body, 401), 401, "UNAUTHORIZED");

        assertThat(count("SELECT COUNT(*) FROM notification WHERE message = 'Текст'")).isZero();
    }

    private long create(String message, Long... employeeIds) {
        return JsonBody.of(api().withToken(manager())
                .post("/notifications", request(message, employeeIds), 201)).longValue("$.id");
    }

    private static Map<String, Object> request(String message, Long... employeeIds) {
        Map<String, Object> body = new HashMap<>();
        body.put("employeeIds", List.of(employeeIds));
        if (message != null) {
            body.put("message", message);
        }
        return body;
    }

    private static List<Long> ids(JsonBody body) {
        return body.maps("$.content").stream()
                .map(notification -> ((Number) notification.get("id")).longValue())
                .toList();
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

    private String technician() {
        return api().login(TestTokens.TECHNICIAN_EMAIL, TestTokens.PASSWORD);
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
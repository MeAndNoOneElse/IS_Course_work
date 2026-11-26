package ru.itmo.is.m7;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.TestTokens;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers REQ §5.2/§5.4 (scope P0), PLAYBOOK §1.3/§9 M7: P1-операции уведомлений
 * ({@code POST /notifications}, {@code POST /notifications/read-all}) не реализуются —
 * маршрутов нет (404) либо метод не поддерживается (405). Заглушек быть не должно.
 */
class NotificationScopeIT extends AbstractIntegrationTest {

    // Covers FR-NTF-4/FR-NTF-5 — отложены (P1).
    @Test
    void p1NotificationOperationsAreAbsent() {
        String manager = manager();

        var create = api().withToken(manager).exchange(HttpMethod.POST, "/notifications",
                Map.of("employeeIds", List.of(1), "message", "Подготовьте инвентарь"), null);
        assertThat(create.getStatusCode().value())
                .as("FR-NTF-5 (P1) не должен быть реализован; тело: %s", create.getBody())
                .isIn(404, 405);

        var readAll = api().withToken(manager).exchange(HttpMethod.POST, "/notifications/read-all", null, null);
        assertThat(readAll.getStatusCode().value())
                .as("FR-NTF-4 (P1) не должен быть реализован; тело: %s", readAll.getBody())
                .isIn(404, 405);
    }

    // Covers P1: массовое прочтение не должно менять состояние уведомлений.
    @Test
    void p1OperationsDoNotChangeNotificationState() {
        api().withToken(manager()).exchange(HttpMethod.POST, "/notifications/read-all", null, null);

        assertThat(jdbc().queryForObject(
                "SELECT isread FROM addressto WHERE employeeid = 2 AND notificationid = 1", Boolean.class))
                .as("состояние AddressTo не изменилось")
                .isFalse();
    }

    private String manager() {
        return api().login(TestTokens.MANAGER_EMAIL, TestTokens.PASSWORD);
    }
}
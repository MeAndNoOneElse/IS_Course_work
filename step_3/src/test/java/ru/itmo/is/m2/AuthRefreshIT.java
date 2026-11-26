package ru.itmo.is.m2;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestCrypto;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AUTH-3, AC-AUTH-5, Module M2 (PLAYBOOK §9/M2, §6.6, NFR-5).
 */
class AuthRefreshIT extends AbstractIntegrationTest {

    // Covers AC-AUTH-5: валидный refresh → новая пара, хэш в БД ротирован.
    @Test
    void refreshRotatesTokenPair() {
        JsonBody login = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
        String oldRefresh = login.text("$.refreshToken");

        JsonBody refreshed = api().refresh(oldRefresh);

        assertThat(refreshed.text("$.tokenType")).isEqualTo("Bearer");
        assertThat(refreshed.intValue("$.expiresIn")).isEqualTo(900);
        assertThat(refreshed.text("$.accessToken")).isNotBlank();
        assertThat(refreshed.text("$.refreshToken"))
                .as("AC-AUTH-5: refresh ротируется")
                .isNotBlank()
                .isNotEqualTo(oldRefresh);
        assertThat(refreshed.longValue("$.user.id")).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(refreshed.text("$.user.role")).isEqualTo("CLIENT");

        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .as("в БД сохранён хэш нового refresh-токена")
                .isEqualTo(TestCrypto.sha256Hex(refreshed.text("$.refreshToken")));
    }

    // Covers AC-AUTH-5: старый refresh после ротации недействителен (использован один раз).
    @Test
    void oldRefreshTokenIsRejectedAfterRotation() {
        String oldRefresh = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD)
                .text("$.refreshToken");
        api().refresh(oldRefresh);

        var response = api().post("/auth/refresh", Map.of("refreshToken", oldRefresh), 401);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("REFRESH_TOKEN_INVALID");
        assertThat(JsonBody.of(response).intValue("$.status")).isEqualTo(401);
    }

    // Covers FR-AUTH-3: срок refresh истёк → 401 REFRESH_TOKEN_INVALID.
    @Test
    void expiredRefreshTokenIsRejected() {
        String refresh = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD)
                .text("$.refreshToken");
        jdbc().update("UPDATE client SET refreshtokenexpiresat = LOCALTIMESTAMP - INTERVAL '1 hour' "
                + "WHERE id = ?", TestTokens.CLIENT_ID);

        var response = api().post("/auth/refresh", Map.of("refreshToken", refresh), 401);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("REFRESH_TOKEN_INVALID");
    }

    // Covers FR-AUTH-3: сначала ищется Employee, затем Client (ротация для сотрудника).
    @Test
    void employeeRefreshRotatesTokenPair() {
        JsonBody login = api().loginJson(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);
        String oldRefresh = login.text("$.refreshToken");

        JsonBody refreshed = api().refresh(oldRefresh);

        assertThat(refreshed.longValue("$.user.id")).isEqualTo(TestTokens.CASHIER_ID);
        assertThat(refreshed.text("$.user.role")).isEqualTo("EMPLOYEE");
        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM employee WHERE id = ?", String.class, TestTokens.CASHIER_ID))
                .isEqualTo(TestCrypto.sha256Hex(refreshed.text("$.refreshToken")));
        assertThat(jdbc().queryForObject(
                "SELECT COUNT(*) FROM client WHERE refreshtokenhash IS NOT NULL", Long.class))
                .as("клиентские сессии не затронуты")
                .isZero();
    }

    // Covers FR-AUTH-3: неизвестный refresh → 401 REFRESH_TOKEN_INVALID.
    @Test
    void unknownRefreshTokenIsRejected() {
        var response = api().post("/auth/refresh",
                Map.of("refreshToken", "unknown-refresh-token"), 401);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("REFRESH_TOKEN_INVALID");
    }

    // Covers FR-AUTH-3: пустой refresh → 400 VALIDATION_ERROR.
    @Test
    void blankRefreshTokenIsValidationError() {
        var response = api().post("/auth/refresh", Map.of("refreshToken", ""), 400);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("VALIDATION_ERROR");
    }
}
package ru.itmo.is.m2;

import org.junit.jupiter.api.Test;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestCrypto;
import ru.itmo.is.support.TestTokens;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AUTH-4, OQ-2, Module M2 (PLAYBOOK §9/M2, §6.6, NFR-5).
 */
class AuthLogoutIT extends AbstractIntegrationTest {

    // Covers FR-AUTH-4: logout обнуляет текущую refresh-сессию.
    @Test
    void logoutClearsRefreshSession() {
        JsonBody login = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
        String accessToken = login.text("$.accessToken");
        String refreshToken = login.text("$.refreshToken");

        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .isNotNull();

        api().logout(accessToken, refreshToken);

        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .as("refresh-хэш очищен")
                .isNull();
        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenexpiresat FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .as("срок refresh-токена очищен")
                .isNull();
    }

    // Covers OQ-2: несовпадающий refresh → 204 идемпотентно, сессия не меняется.
    @Test
    void logoutWithMismatchedRefreshKeepsSession() {
        JsonBody login = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
        String accessToken = login.text("$.accessToken");
        String hashBefore = jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID);

        api().withToken(accessToken).post("/auth/logout",
                Map.of("refreshToken", "another-session-token"), 204);

        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .as("OQ-2: при несовпадении хэш не меняется")
                .isEqualTo(hashBefore);
        assertThat(TestCrypto.looksLikeSha256Hex(hashBefore)).isTrue();
    }

    // Covers OQ-2: повторный logout после успешного — снова 204 (идемпотентно).
    @Test
    void repeatedLogoutIsIdempotent() {
        JsonBody login = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);
        String accessToken = login.text("$.accessToken");
        String refreshToken = login.text("$.refreshToken");

        api().logout(accessToken, refreshToken);
        api().logout(accessToken, refreshToken);

        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .isNull();
    }

    // Covers FR-AUTH-4: без access-токена → 401 UNAUTHORIZED.
    @Test
    void logoutWithoutAccessTokenIsRejected() {
        JsonBody login = api().loginJson(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);

        var response = api().post("/auth/logout",
                Map.of("refreshToken", login.text("$.refreshToken")), 401);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("UNAUTHORIZED");
        assertThat(jdbc().queryForObject(
                "SELECT refreshtokenhash FROM client WHERE id = ?", String.class, TestTokens.CLIENT_ID))
                .as("сессия не тронута")
                .isNotNull();
    }

    // Covers §6.4: битый access-токен → 401 UNAUTHORIZED.
    @Test
    void logoutWithBrokenAccessTokenIsRejected() {
        var response = api().withToken("not-a-jwt").post("/auth/logout",
                Map.of("refreshToken", "whatever"), 401);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("UNAUTHORIZED");
    }
}
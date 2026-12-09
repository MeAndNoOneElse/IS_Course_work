package ru.itmo.is.m2;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.JwtService;
import ru.itmo.is.support.AbstractIntegrationTest;
import ru.itmo.is.support.JsonBody;
import ru.itmo.is.support.TestTokens;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers FR-AUTH-5, AC-AUTH-6, Module M2 (PLAYBOOK §9/M2, §6.4, §7.2).
 */
class AuthMeIT extends AbstractIntegrationTest {

    private static final MediaType PROBLEM_JSON = MediaType.parseMediaType("application/problem+json");

    @Autowired
    private JwtService jwtService;

    @Autowired
    private JwtEncoder jwtEncoder;

    // Covers AC-AUTH-6: без токена → 401 UNAUTHORIZED.
    @Test
    void meWithoutTokenIsRejected() {
        var response = api().get("/auth/me", 401);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).isEqualTo("UNAUTHORIZED");
        assertThat(body.text("$.instance")).isEqualTo("/api/auth/me");
        assertThat(response.getHeaders().getContentType()).isNotNull();
        assertThat(response.getHeaders().getContentType().isCompatibleWith(PROBLEM_JSON)).isTrue();
    }

    // Covers AC-AUTH-6: данные клиента совпадают с БД.
    @Test
    void meReturnsClientFromDatabase() {
        String accessToken = api().login(TestTokens.CLIENT_EMAIL, TestTokens.PASSWORD);

        JsonBody body = api().withToken(accessToken).getJson("/auth/me", 200);

        assertThat(body.longValue("$.id")).isEqualTo(TestTokens.CLIENT_ID);
        assertThat(body.text("$.type")).isEqualTo("CLIENT");
        assertThat(body.text("$.role")).isEqualTo("CLIENT");
        assertThat(body.text("$.name")).isEqualTo("Демо Клиент");
        assertThat(body.text("$.email")).isEqualTo(TestTokens.CLIENT_EMAIL);
        assertThat(body.value("$.position")).isNull();
        assertThat(body.value("$.spotId")).isNull();
        assertThat(body.value("$.spotAddress")).as("у клиента нет точки").isNull();
    }

    // Covers AC-AUTH-6: spotAddress — адрес точки сотрудника.
    @Test
    void meReturnsEmployeeSpotAddress() {
        String accessToken = api().login(TestTokens.CASHIER_EMAIL, TestTokens.PASSWORD);

        JsonBody body = api().withToken(accessToken).getJson("/auth/me", 200);

        assertThat(body.text("$.type")).isEqualTo("EMPLOYEE");
        assertThat(body.text("$.role")).isEqualTo("EMPLOYEE");
        assertThat(body.text("$.position")).isEqualTo("CASHIER");
        assertThat(body.longValue("$.spotId")).isEqualTo(1L);
        assertThat(body.text("$.spotAddress")).isEqualTo("ул. Горная, 15 (Курорт Альфа)");
    }

    // Covers FR-AUTH-5: sub не найден в БД → 401 UNAUTHORIZED.
    @Test
    void meForUnknownUserIsRejected() {
        String token = jwtService.issueAccessToken(new AppPrincipal(999L, UserType.CLIENT,
                "ghost@example.com", UserRole.CLIENT, null, null));

        var response = api().withToken(token).get("/auth/me", 401);

        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("UNAUTHORIZED");
    }

    // Covers FR-AUTH-5: пользователь удалён после выдачи токена → 401 UNAUTHORIZED.
    @Test
    void meForDeletedUserIsRejected() {
        JsonBody registration = api().registerClient("Удаляемый Клиент", "deleted.client@example.com",
                "Password1!");
        String accessToken = registration.text("$.accessToken");
        long clientId = registration.longValue("$.user.id");

        assertThat(api().withToken(accessToken).getJson("/auth/me", 200).longValue("$.id"))
                .isEqualTo(clientId);

        jdbc().update("DELETE FROM client WHERE id = ?", clientId);

        var response = api().withToken(accessToken).get("/auth/me", 401);
        assertThat(JsonBody.of(response).text("$.code")).isEqualTo("UNAUTHORIZED");
    }

    // Covers AC-AUTH-6: истёкший access → 401 TOKEN_EXPIRED (не UNAUTHORIZED).
    @Test
    void meWithExpiredAccessTokenReportsTokenExpired() {
        String expiredToken = expiredAccessToken();

        var response = api().withToken(expiredToken).get("/auth/me", 401);

        JsonBody body = JsonBody.of(response);
        assertThat(body.text("$.code")).as("истёкший exp → TOKEN_EXPIRED (REQ §3.2)").isEqualTo("TOKEN_EXPIRED");
        assertThat(body.intValue("$.status")).isEqualTo(401);
    }

    /**
     * Токен подписан тем же секретом/алгоритмом, что и рабочий (бин {@link JwtEncoder}),
     * но {@code exp} в прошлом: проверяется именно ветка JwtFilter → TOKEN_EXPIRED.
     */
    private String expiredAccessToken() {
        Instant issuedAt = Instant.now().minusSeconds(3_600);
        JwtClaimsSet claims = JwtClaimsSet.builder()
                .subject("CLIENT:" + TestTokens.CLIENT_ID)
                .issuedAt(issuedAt)
                .expiresAt(issuedAt.plusSeconds(900))
                .issuer("winter-rental")
                .claim("type", UserType.CLIENT.name())
                .claim("role", UserRole.CLIENT.name())
                .build();
        return jwtEncoder
                .encode(JwtEncoderParameters.from(JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
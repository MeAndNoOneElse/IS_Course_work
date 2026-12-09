package ru.itmo.is.unit;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import ru.itmo.is.common.api.EmployeePositionApi;
import ru.itmo.is.common.api.UserRole;
import ru.itmo.is.common.api.UserType;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.security.JwtService;
import ru.itmo.is.support.AbstractIntegrationTest;

import java.time.Duration;
import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers NFR-4 / PLAYBOOK §6.2 (M-09, C-04), §9-M1 п.11, unit-набор M1.
 *
 * <p>Токен выпускается реальным {@link JwtService} и проверяется боевым {@link JwtDecoder}
 * (HS256 + секрет из {@code application-test.yaml}), поэтому проверяются и подпись, и claims.
 */
class JwtServiceTest extends AbstractIntegrationTest {

    private static final long EXPECTED_TTL_SECONDS = 900L;

    @Autowired private JwtService jwtService;
    @Autowired private JwtDecoder jwtDecoder;

    // Covers NFR-4: клиентский токен.
    @Test
    void clientTokenContainsRequiredClaims() {
        AppPrincipal principal = new AppPrincipal(3L, UserType.CLIENT, "client@demo.ru",
                UserRole.CLIENT, null, null);

        Jwt jwt = jwtDecoder.decode(jwtService.issueAccessToken(principal));

        assertThat(jwt.getSubject()).isEqualTo("CLIENT:3");
        assertThat(jwt.getClaimAsString("type")).isEqualTo("CLIENT");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("CLIENT");
        assertThat(jwt.getClaimAsString("position")).isNull();
        // getClaim(String) генеричен; отсутствующий claim должен быть именно null (не "" и не 0)
        Object spotIdClaim = jwt.getClaim("spotId");
        assertThat(spotIdClaim).as("у клиента нет claim spotId").isNull();
        assertThat(jwt.getClaimAsString("iss")).isEqualTo("winter-rental");
        assertTtlAndAlgorithm(jwt);
    }

    // Covers NFR-4 / A-4: сотрудник-кассир.
    @Test
    void employeeTokenContainsPositionAndSpot() {
        AppPrincipal principal = new AppPrincipal(1L, UserType.EMPLOYEE, "cashier@demo.ru",
                UserRole.EMPLOYEE, EmployeePositionApi.CASHIER, 1L);

        Jwt jwt = jwtDecoder.decode(jwtService.issueAccessToken(principal));

        assertThat(jwt.getSubject()).isEqualTo("EMPLOYEE:1");
        assertThat(jwt.getClaimAsString("type")).isEqualTo("EMPLOYEE");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("EMPLOYEE");
        assertThat(jwt.getClaimAsString("position")).isEqualTo("CASHIER");
        assertThat(((Number) jwt.getClaim("spotId")).longValue()).isEqualTo(1L);
        assertTtlAndAlgorithm(jwt);
    }

    // Covers A-1 / NFR-4: менеджер.
    @Test
    void managerTokenHasManagerRole() {
        AppPrincipal principal = new AppPrincipal(2L, UserType.EMPLOYEE, "manager@demo.ru",
                UserRole.MANAGER, EmployeePositionApi.MANAGER, 2L);

        Jwt jwt = jwtDecoder.decode(jwtService.issueAccessToken(principal));

        assertThat(jwt.getSubject()).isEqualTo("EMPLOYEE:2");
        assertThat(jwt.getClaimAsString("role")).isEqualTo("MANAGER");
        assertThat(jwt.getClaimAsString("position")).isEqualTo("MANAGER");
        assertThat(((Number) jwt.getClaim("spotId")).longValue()).isEqualTo(2L);
        assertTtlAndAlgorithm(jwt);
    }

    // Covers NFR-4: accessTtlSeconds() = 900 и совпадает с exp - iat.
    @Test
    void accessTokenTtlIsNineHundredSeconds() {
        assertThat(jwtService.accessTtlSeconds()).isEqualTo(EXPECTED_TTL_SECONDS);
    }

    private void assertTtlAndAlgorithm(Jwt jwt) {
        assertThat(jwt.getHeaders()).as("алгоритм подписи").containsEntry("alg", "HS256");

        Instant issuedAt = jwt.getIssuedAt();
        Instant expiresAt = jwt.getExpiresAt();
        assertThat(issuedAt).as("claim iat").isNotNull();
        assertThat(expiresAt).as("claim exp").isNotNull();
        assertThat(Duration.between(issuedAt, expiresAt).getSeconds())
                .as("TTL access-токена (NFR-4)")
                .isEqualTo(EXPECTED_TTL_SECONDS);
    }
}
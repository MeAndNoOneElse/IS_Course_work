package ru.itmo.is.common.security;

import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;
import ru.itmo.is.common.config.AppProperties;

import java.time.Instant;

/** Выдача access-JWT (PLAYBOOK §6.2, NFR-4). Только HS256, секрет — из {@code app.jwt.secret}. */
@Component
public class JwtService {

    private final JwtEncoder jwtEncoder;
    private final AppProperties appProperties;

    public JwtService(JwtEncoder jwtEncoder, AppProperties appProperties) {
        this.jwtEncoder = jwtEncoder;
        this.appProperties = appProperties;
    }

    public String issueAccessToken(AppPrincipal principal) {
        Instant issuedAt = Instant.now();
        Instant expiresAt = issuedAt.plusSeconds(accessTtlSeconds());

        JwtClaimsSet.Builder claims = JwtClaimsSet.builder()
                .subject(principal.getName())
                .issuedAt(issuedAt)
                .expiresAt(expiresAt)
                .issuer(appProperties.jwt().issuer())
                .claim("type", principal.type().name())
                .claim("role", principal.role().name());
        if (principal.position() != null) {
            claims.claim("position", principal.position().name());
        }
        if (principal.spotId() != null) {
            claims.claim("spotId", principal.spotId());
        }

        JwsHeader header = JwsHeader.with(MacAlgorithm.HS256).build();
        return jwtEncoder.encode(JwtEncoderParameters.from(header, claims.build())).getTokenValue();
    }

    public long accessTtlSeconds() {
        return appProperties.jwt().accessTtlSeconds();
    }
}
package ru.itmo.is.common.security;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.config.AppProperties;
import ru.itmo.is.common.persistence.DbClock;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HexFormat;

/** Opaque refresh-токены: 32 случайных байта, в БД — SHA-256 hex (NFR-5, D-30). */
@Component
public class RefreshTokenService {

    public record Generated(String rawToken, String sha256Hex, LocalDateTime expiresAt) {
    }

    private static final int TOKEN_BYTES = 32;
    private static final SecureRandom RANDOM = new SecureRandom();

    private final AppProperties appProperties;
    private final DbClock dbClock;

    public RefreshTokenService(AppProperties appProperties, DbClock dbClock) {
        this.appProperties = appProperties;
        this.dbClock = dbClock;
    }

    public Generated generate() {
        byte[] randomBytes = new byte[TOKEN_BYTES];
        RANDOM.nextBytes(randomBytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(randomBytes);
        LocalDateTime expiresAt = dbClock.now().plusDays(appProperties.jwt().refreshTtlDays());
        return new Generated(rawToken, sha256Hex(rawToken), expiresAt);
    }

    public String sha256Hex(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 недоступен", exception);
        }
    }
}
package ru.itmo.is.support;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Криптографические проверки контракта в тестах: NFR-5 (в БД только SHA-256 hex) и
 * NFR-6 (пароли — BCrypt, не открытый текст). Считается независимо от main-кода, чтобы
 * тест не подтверждал реализацию её же кодом.
 */
public final class TestCrypto {

    private TestCrypto() {
    }

    /** SHA-256 в hex lower-case (64 символа) — ровно то, что хранит {@code RefreshTokenHash}. */
    public static String sha256Hex(String rawToken) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(rawToken.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 недоступен", exception);
        }
    }

    /** BCrypt-хэш с префиксом {@code $2a$}/{@code $2b$}/{@code $2y$} (NFR-6). */
    public static boolean looksLikeBcrypt(String value) {
        return value != null && value.matches("^\\$2[aby]\\$\\d{2}\\$.{53}$");
    }

    /** 64 hex-символа lower-case (формат {@code RefreshTokenHash}). */
    public static boolean looksLikeSha256Hex(String value) {
        return value != null && value.matches("^[0-9a-f]{64}$");
    }
}
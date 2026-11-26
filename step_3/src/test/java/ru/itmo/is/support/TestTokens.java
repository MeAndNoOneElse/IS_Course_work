package ru.itmo.is.support;

/**
 * Демо-учётки из {@code db/README.md} / {@code db/02_seed.sql}: пароль у всех
 * один — {@code Password1!}; BCrypt-хэш лежит в {@code db/reset.sql}.
 */
public final class TestTokens {

    public static final String PASSWORD = "Password1!";

    public static final String CLIENT_EMAIL = "client@demo.ru";
    public static final String IVAN_EMAIL = "ivan.i@example.com";
    public static final String ANNA_EMAIL = "anna.s@example.com";

    public static final String CASHIER_EMAIL = "cashier@demo.ru";
    public static final String MANAGER_EMAIL = "manager@demo.ru";
    public static final String TECHNICIAN_EMAIL = "technician@demo.ru";

    /** Идентификаторы соответствуют {@code db/reset.sql} (фиксированные id). */
    public static final long CASHIER_ID = 1L;
    public static final long MANAGER_ID = 2L;
    public static final long TECHNICIAN_ID = 3L;

    public static final long IVAN_ID = 1L;
    public static final long ANNA_ID = 2L;
    public static final long CLIENT_ID = 3L;

    private TestTokens() {
    }
}
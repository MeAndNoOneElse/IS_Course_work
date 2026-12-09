package ru.itmo.is.unit;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;

import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.sql.SQLException;

/**
 * Фабрика «настоящих» исключений доступа к данным для unit-тестов §7.3/§7.4.
 *
 * <p>Драйвер PostgreSQL объявлен в {@code build.gradle} как {@code runtimeOnly}, поэтому
 * {@code org.postgresql.util.PSQLException} не виден на compile-classpath тестов и создаётся
 * рефлексией. Это единственная причина рефлексии: сами трансляторы
 * ({@code PlpgsqlExceptionTranslator}, {@code DbConstraintTranslator}) вызываются напрямую.
 */
final class PsqlErrors {

    /** SQLState, с которым pl/pgsql делает {@code RAISE EXCEPTION}. */
    private static final String RAISE_SQL_STATE = "P0001";

    private PsqlErrors() {
    }

    /** {@code DataAccessException} с реальным {@code PSQLException} (SQLState P0001). */
    static DataAccessResourceFailureException plpgsql(String message) {
        return new DataAccessResourceFailureException(message, psqlException(RAISE_SQL_STATE, message));
    }

    /** {@code DataIntegrityViolationException} с реальным {@code PSQLException} и кодом SQLState. */
    static DataIntegrityViolationException integrity(String sqlStateCode, String message) {
        return new DataIntegrityViolationException(message, psqlException(sqlStateCode, message));
    }

    private static SQLException psqlException(String sqlStateCode, String message) {
        try {
            Class<?> exceptionType = Class.forName("org.postgresql.util.PSQLException");
            Class<?> stateType = Class.forName("org.postgresql.util.PSQLState");
            Constructor<?> constructor = exceptionType.getConstructor(String.class, stateType);
            return (SQLException) constructor.newInstance(message, state(stateType, sqlStateCode));
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException(
                    "не удалось создать org.postgresql.util.PSQLException: драйвер должен быть в runtime classpath",
                    exception);
        }
    }

    private static Object state(Class<?> stateType, String sqlStateCode) throws ReflectiveOperationException {
        Object[] constants = stateType.getEnumConstants();
        if (constants != null) {
            Method getState = stateType.getMethod("getState");
            for (Object constant : constants) {
                String name = ((Enum<?>) constant).name();
                String value = String.valueOf(getState.invoke(constant));
                if (name.equals(sqlStateCode) || sqlStateCode.equals(value)) {
                    return constant;
                }
            }
        }
        // В pgjdbc нет константы для P0001: транслятор §7.3 сопоставляет по сообщению,
        // поэтому для этого кода достаточно любой валидной PSQLState.
        return stateType.getMethod("valueOf", String.class).invoke(null, "UNKNOWN_STATE");
    }
}
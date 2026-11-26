package ru.itmo.is.unit;

import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.dao.DataIntegrityViolationException;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Мост к трансляторам ошибок ({@code PlpgsqlExceptionTranslator}, {@code DbConstraintTranslator}).
 *
 * <p>PLAYBOOK §7.3/§7.4 фиксирует <b>поведение</b> (regex → {@link ErrorCode}), но не Java-сигнатуру
 * классов, поэтому вызов выполняется через reflection: тест остаётся валидным и для статического
 * утилитного метода, и для {@code @Component}-бина с конструктором без аргументов.
 *
 * <p>Драйвер PostgreSQL подключён как {@code runtimeOnly}, поэтому реальный
 * {@code org.postgresql.util.PSQLException} тоже создаётся reflection-ом (§7.3 требует
 * проверить именно его).
 */
final class ErrorTranslatorSupport {

    private ErrorTranslatorSupport() {
    }

    static ErrorCode translatePlpgsql(Throwable error) {
        return translate("ru.itmo.is.common.error.PlpgsqlExceptionTranslator", error);
    }

    static ErrorCode translateDbConstraint(Throwable error) {
        return translate("ru.itmo.is.common.error.DbConstraintTranslator", error);
    }

    /** {@code DataAccessException} с реальным {@code PSQLException} внутри и SQLState 'P0001'. */
    static DataAccessResourceFailureException psqlDataAccess(String message) {
        return wrap("P0001", message);
    }

    static DataAccessResourceFailureException psqlDataAccess(String sqlStateConstant, String message) {
        return wrap(sqlStateConstant, message);
    }

    /** {@code DataIntegrityViolationException} (SQLState 23505/23503/23502) с реальным PSQLException. */
    static DataIntegrityViolationException psqlIntegrityViolation(String sqlStateConstant, String message) {
        SQLException cause = newPsqlException(message, sqlStateConstant);
        return new DataIntegrityViolationException(message, cause);
    }

    private static DataAccessResourceFailureException wrap(String sqlStateConstant, String message) {
        SQLException cause = newPsqlException(message, sqlStateConstant);
        return new DataAccessResourceFailureException(message, cause);
    }

    private static SQLException newPsqlException(String message, String sqlStateConstant) {
        try {
            Class<?> psqlException = Class.forName("org.postgresql.util.PSQLException");
            Class<?> psqlState = Class.forName("org.postgresql.util.PSQLState");

            Object state = null;
            Object[] constants = psqlState.getEnumConstants();
            if (constants == null) {
                Method valuesMethod = psqlState.getMethod("values");
                constants = (Object[]) valuesMethod.invoke(null);
            }
            Method getState = psqlState.getMethod("getState");
            for (Object constant : constants) {
                String name = ((Enum<?>) constant).name();
                String code = (String) getState.invoke(constant);
                if (name.equals(sqlStateConstant) || sqlStateConstant.equals(code)) {
                    state = constant;
                    break;
                }
            }
            if (state == null) {
                // PostgreSQL JDBC does not define a PSQLState constant for custom
                // PL/pgSQL raise (P0001). The translator matches by message, so the
                // closest driver constant is sufficient to build a real PSQLException.
                state = psqlState.getMethod("valueOf", String.class).invoke(null, "UNKNOWN_STATE");
            }

            Constructor<?> constructor = psqlException.getConstructor(String.class, psqlState);
            return (SQLException) constructor.newInstance(message, state);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(
                    "не удалось создать org.postgresql.util.PSQLException (драйвер должен быть в runtime classpath)", e);
        }
    }

    private static ErrorCode translate(String className, Throwable error) {
        Class<?> type;
        try {
            type = Class.forName(className);
        } catch (ClassNotFoundException e) {
            throw new AssertionError("класс " + className + " не найден (M1: он должен существовать)", e);
        }

        Method method = resolveMethod(type, error);
        Object target = Modifier.isStatic(method.getModifiers()) ? null : instantiate(type);
        Object result;
        try {
            method.setAccessible(true);
            result = method.invoke(target, error);
        } catch (InvocationTargetException e) {
            throw new AssertionError(className + "." + method.getName()
                    + " бросил исключение вместо возврата кода", e.getTargetException());
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("не удалось вызвать " + className + "." + method.getName(), e);
        }

        if (result instanceof ApiException apiException) {
            return apiException.code();
        }
        if (result instanceof ErrorCode code) {
            return code;
        }
        throw new AssertionError(className + "." + method.getName()
                + " должен возвращать ApiException или ErrorCode, а вернул " + result);
    }

    private static Method resolveMethod(Class<?> type, Throwable error) {
        List<Method> candidates = new ArrayList<>();
        for (Method method : type.getDeclaredMethods()) {
            if (method.getParameterCount() != 1) {
                continue;
            }
            if (!method.getParameterTypes()[0].isInstance(error)) {
                continue;
            }
            candidates.add(method);
        }
        return candidates.stream()
                .filter(method -> method.getName().equals("translate"))
                .findFirst()
                .or(() -> candidates.stream()
                        .filter(method -> method.getName().toLowerCase(Locale.ROOT).contains("translat"))
                        .findFirst())
                .orElseThrow(() -> new AssertionError("в " + type.getName()
                        + " нет метода перевода ошибки, принимающего " + error.getClass().getSimpleName()));
    }

    private static Object instantiate(Class<?> type) {
        try {
            Constructor<?> constructor = type.getDeclaredConstructor();
            constructor.setAccessible(true);
            return constructor.newInstance();
        } catch (ReflectiveOperationException e) {
            throw new AssertionError("не удалось создать " + type.getName()
                    + " без Spring-контекста: нужен публичный/приватный конструктор без аргументов", e);
        }
    }
}
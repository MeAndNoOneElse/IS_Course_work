package ru.itmo.is.common.error;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.lang.reflect.Method;
import java.sql.SQLException;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Переводит исключения pl/pgsql (сообщения из {@code step_2/function_*.sql},
 * {@code step_2/triggers.sql}) в детерминированный {@link ErrorCode} (PLAYBOOK §7.3, C-06, M-10R).
 *
 * <p>Правила применяются строго по порядку, первое совпадение выигрывает. Сравнение —
 * {@code find()} без {@code ^}, регистр не важен: сообщение может прийти с префиксом
 * {@code ERROR:} или в обёртке драйвера.
 */
@Component
public class PlpgsqlExceptionTranslator {

    private static final int PATTERN_FLAGS = Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE;

    private record Rule(Pattern pattern, ErrorCode code) {
    }

    private static final List<Rule> RULES = List.of(
            rule("Аренда с ID \\d+ уже закрыта", ErrorCode.RENT_ALREADY_CLOSED),
            rule("Инвентарь с ID \\d+ не числится на точке проката", ErrorCode.INVENTORY_NOT_ON_SPOT),
            rule("Инвентарь ID \\d+ отсутствует на точке отправителя", ErrorCode.INVENTORY_NOT_ON_SPOT),
            rule("Инвентарь с ID \\d+ поврежден \\(damaged\\)", ErrorCode.INVENTORY_NOT_AVAILABLE),
            rule("Инвентарь с ID \\d+ недоступен для выдачи", ErrorCode.INVENTORY_NOT_AVAILABLE),
            rule("Невозможно забронировать неисправный", ErrorCode.INVENTORY_NOT_AVAILABLE),
            rule("Инвентарь с ID \\d+ забронирован другим клиентом", ErrorCode.BOOKING_CONFLICT),
            rule("Инвентарь имеет статус booked, но подходящая бронь", ErrorCode.BOOKING_CONFLICT),
            rule("Конфликт времени бронирования", ErrorCode.BOOKING_CONFLICT),
            rule("Время окончания бронирования", ErrorCode.VALIDATION_ERROR),
            rule("Инвентарь с ID \\d+ не найден", ErrorCode.NOT_FOUND),
            rule("Аренда с ID \\d+ не найдена", ErrorCode.NOT_FOUND)
    );

    private static Rule rule(String regex, ErrorCode code) {
        return new Rule(Pattern.compile(regex, PATTERN_FLAGS), code);
    }

    public ApiException translate(DataAccessException error) {
        String message = message(error);
        for (Rule rule : RULES) {
            if (rule.pattern().matcher(message).find()) {
                return new ApiException(rule.code(), message);
            }
        }
        return new ApiException(ErrorCode.INTERNAL_ERROR, message);
    }

    /** Чистое сообщение сервера без префикса {@code ERROR:} (если доступно), иначе сообщение SQLException. */
    static String message(Throwable error) {
        SQLException sqlException = sqlException(error);
        if (sqlException != null) {
            String serverMessage = serverMessage(sqlException);
            if (serverMessage != null && !serverMessage.isBlank()) {
                return serverMessage;
            }
            if (sqlException.getMessage() != null && !sqlException.getMessage().isBlank()) {
                return sqlException.getMessage();
            }
        }
        String message = error.getMessage();
        return message == null || message.isBlank() ? "Ошибка базы данных" : message;
    }

    static String sqlState(Throwable error) {
        SQLException sqlException = sqlException(error);
        return sqlException == null ? null : sqlException.getSQLState();
    }

    private static SQLException sqlException(Throwable error) {
        Throwable current = error;
        while (current != null) {
            if (current instanceof SQLException sqlException) {
                return sqlException;
            }
            current = current.getCause();
        }
        return null;
    }

    /**
     * Драйвер PostgreSQL подключён как {@code runtimeOnly}, поэтому
     * {@code PSQLException.getServerErrorMessage()} вызывается рефлексией.
     */
    private static String serverMessage(SQLException sqlException) {
        try {
            Method serverErrorMethod = sqlException.getClass().getMethod("getServerErrorMessage");
            Object serverError = serverErrorMethod.invoke(sqlException);
            if (serverError == null) {
                return null;
            }
            Method messageMethod = serverError.getClass().getMethod("getMessage");
            Object message = messageMethod.invoke(serverError);
            return message == null ? null : message.toString();
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            return null;
        }
    }
}
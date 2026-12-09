package ru.itmo.is.common.error;

import org.springframework.dao.DataAccessException;
import org.springframework.stereotype.Component;

import java.util.Locale;

/**
 * Переводит нарушения ограничений БД в {@link ErrorCode} (PLAYBOOK §7.4).
 */
@Component
public class DbConstraintTranslator {

    private static final String UNIQUE_VIOLATION = "23505";

    public ApiException translate(DataAccessException error) {
        String sqlState = PlpgsqlExceptionTranslator.sqlState(error);
        String message = PlpgsqlExceptionTranslator.message(error);

        if (UNIQUE_VIOLATION.equals(sqlState)) {
            String lower = message.toLowerCase(Locale.ROOT);
            if (lower.contains("client_email_key") || lower.contains("ux_employee_email_lower")) {
                return new ApiException(ErrorCode.EMAIL_TAKEN, message);
            }
        }
        return new ApiException(ErrorCode.INTERNAL_ERROR, message);
    }
}
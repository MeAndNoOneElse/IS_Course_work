package ru.itmo.is.unit;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §7.1, §7.3, §7.4 (C-06, M-10R), unit-набор M1 (§10.5, M-08).
 */
class ErrorMappingTest {

    // Covers §7.1 / REQ §3.2: полная таблица кодов и HTTP-статусов.
    @Test
    void errorCodeTableMatchesContract() {
        assertMapping(ErrorCode.VALIDATION_ERROR, 400);
        assertMapping(ErrorCode.INVALID_CREDENTIALS, 401);
        assertMapping(ErrorCode.TOKEN_EXPIRED, 401);
        assertMapping(ErrorCode.REFRESH_TOKEN_INVALID, 401);
        assertMapping(ErrorCode.UNAUTHORIZED, 401);
        assertMapping(ErrorCode.FORBIDDEN, 403);
        assertMapping(ErrorCode.NOT_FOUND, 404);
        assertMapping(ErrorCode.EMAIL_TAKEN, 409);
        assertMapping(ErrorCode.BOOKING_CONFLICT, 409);
        assertMapping(ErrorCode.INVENTORY_NOT_AVAILABLE, 409);
        assertMapping(ErrorCode.INVENTORY_NOT_ON_SPOT, 409);
        assertThat(ErrorCode.values()).hasSize(15);
    }

    // Covers §7.1: ApiException переносит код, detail и errors.
    @Test
    void apiExceptionCarriesContractData() {
        ApiException detailed = new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem("items[0].size", "должно быть больше 0")));

        assertThat(detailed).isInstanceOf(RuntimeException.class);
        assertThat(detailed.code()).isEqualTo(ErrorCode.VALIDATION_ERROR);
        assertThat(detailed.detail()).isEqualTo("Тело запроса невалидно");
        assertThat(detailed.errors()).containsExactly(new FieldErrorItem("items[0].size", "должно быть больше 0"));

        ApiException simple = new ApiException(ErrorCode.NOT_FOUND, "Объект не найден");
        assertThat(simple.code()).isEqualTo(ErrorCode.NOT_FOUND);
        assertThat(simple.detail()).isEqualTo("Объект не найден");
    }

    // Covers §7.3, строка 8 (C-06): «booked без подходящей брони» → BOOKING_CONFLICT, а не NOT_FOUND.
    @Test
    void bookedWithoutSuitableBookingIsBookingConflict() {
        ErrorCode code = ErrorTranslatorSupport.translatePlpgsql(ErrorTranslatorSupport.psqlDataAccess(
                "Инвентарь имеет статус booked, но подходящая бронь для клиента 7 не найдена"));

        assertThat(code).as("подстрока «не найдена» не должна давать NOT_FOUND")
                .isEqualTo(ErrorCode.BOOKING_CONFLICT);
    }

    // Covers §7.3 / M-10R: реальный PSQLException с префиксом "ERROR:" не мешает поиску.
    @Test
    void realPsqlExceptionWithErrorPrefixIsTranslated() {
        ErrorCode code = ErrorTranslatorSupport.translatePlpgsql(ErrorTranslatorSupport.psqlDataAccess(
                "ERROR: Аренда с ID 5 уже закрыта"));

        assertThat(code).isEqualTo(ErrorCode.RENT_ALREADY_CLOSED);
    }

    // Covers §7.3: неизвестное сообщение → INTERNAL_ERROR.
    @Test
    void unknownMessageIsInternalError() {
        assertThat(ErrorTranslatorSupport.translatePlpgsql(
                ErrorTranslatorSupport.psqlDataAccess("какая-то новая ошибка БД")))
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    // Covers §7.4: регистронезависимая уникальность email сотрудника.
    @Test
    void duplicateEmployeeEmailIsEmailTaken() {
        ErrorCode code = ErrorTranslatorSupport.translateDbConstraint(
                ErrorTranslatorSupport.psqlIntegrityViolation("23505",
                        "ERROR: duplicate key value violates unique constraint \"ux_employee_email_lower\""));

        assertThat(code).isEqualTo(ErrorCode.EMAIL_TAKEN);
    }

    // Covers §7.4: уникальность email клиента.
    @Test
    void duplicateClientEmailIsEmailTaken() {
        ErrorCode code = ErrorTranslatorSupport.translateDbConstraint(
                ErrorTranslatorSupport.psqlIntegrityViolation("23505",
                        "ERROR: duplicate key value violates unique constraint \"client_email_key\""));

        assertThat(code).isEqualTo(ErrorCode.EMAIL_TAKEN);
    }

    // Covers §7.4: прочие нарушения целостности → INTERNAL_ERROR (входные данные предпроверяются).
    @Test
    void otherIntegrityViolationsAreInternalErrors() {
        assertThat(ErrorTranslatorSupport.translateDbConstraint(
                ErrorTranslatorSupport.psqlIntegrityViolation("23503",
                        "ERROR: insert or update on table \"rent\" violates foreign key constraint \"rent_spotid_fkey\"")))
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
        assertThat(ErrorTranslatorSupport.translateDbConstraint(
                ErrorTranslatorSupport.psqlIntegrityViolation("23502",
                        "ERROR: null value in column \"price\" violates not-null constraint")))
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    private static void assertMapping(ErrorCode code, int expectedStatus) {
        assertThat(code.httpStatus()).as("%s: HTTP-статус", code).isEqualTo(expectedStatus);
        assertThat(code.title())
                .as("%s: title = reason phrase HTTP-статуса (§7.2)", code)
                .isEqualTo(HttpStatus.valueOf(expectedStatus).getReasonPhrase());
    }
}
package ru.itmo.is.unit;

import org.junit.jupiter.api.Test;
import ru.itmo.is.common.error.ErrorCode;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §7.3 (C-06, M-10R): сообщения pl/pgsql из {@code step_2/function_*.sql} и
 * {@code step_2/triggers.sql} → детерминированный {@link ErrorCode}. Правила применяются по
 * порядку, первое совпадение выигрывает; поиск — {@code find()} без {@code ^}, регистр не важен.
 */
class PlpgsqlExceptionTranslatorTest {

    // Строки 1-12 таблицы §7.3.
    @Test
    void messagesAreTranslatedInDeclaredOrder() {
        assertCode("Аренда с ID 5 уже закрыта", ErrorCode.RENT_ALREADY_CLOSED);

        assertCode("Инвентарь с ID 7 не числится на точке проката 1", ErrorCode.INVENTORY_NOT_ON_SPOT);
        assertCode("Инвентарь ID 7 отсутствует на точке отправителя (SpotID: 1)",
                ErrorCode.INVENTORY_NOT_ON_SPOT);

        assertCode("Инвентарь с ID 7 поврежден (damaged) и не может быть выдан",
                ErrorCode.INVENTORY_NOT_AVAILABLE);
        assertCode("Инвентарь с ID 7 недоступен для выдачи (текущий статус: rented)",
                ErrorCode.INVENTORY_NOT_AVAILABLE);
        assertCode("Невозможно забронировать неисправный или списанный инвентарь (ID: 7)",
                ErrorCode.INVENTORY_NOT_AVAILABLE);

        assertCode("Инвентарь с ID 7 забронирован другим клиентом на пересекающееся время",
                ErrorCode.BOOKING_CONFLICT);
        assertCode("Инвентарь имеет статус booked, но подходящая бронь для клиента 7 не найдена",
                ErrorCode.BOOKING_CONFLICT);
        assertCode("Конфликт времени бронирования для инвентаря ID 7", ErrorCode.BOOKING_CONFLICT);

        assertCode("Время окончания бронирования (2026-01-02 10:00:00) должно быть позже времени "
                + "начала (2026-01-01 10:00:00)", ErrorCode.VALIDATION_ERROR);

        assertCode("Инвентарь с ID 7 не найден", ErrorCode.NOT_FOUND);
        assertCode("Аренда с ID 7 не найдена", ErrorCode.NOT_FOUND);
    }

    // M-10R: сообщение приходит с префиксом ERROR: — правило всё равно срабатывает.
    @Test
    void errorPrefixDoesNotBreakMatching() {
        assertThat(ErrorTranslatorSupport.translatePlpgsql(
                ErrorTranslatorSupport.psqlDataAccess("ERROR: Инвентарь с ID 7 не найден")))
                .isEqualTo(ErrorCode.NOT_FOUND);
    }

    // §7.3: сравнение без учёта регистра (CASE_INSENSITIVE | UNICODE_CASE).
    @Test
    void matchingIsCaseInsensitive() {
        assertThat(ErrorTranslatorSupport.translatePlpgsql(
                ErrorTranslatorSupport.psqlDataAccess("АРЕНДА С ID 5 УЖЕ ЗАКРЫТА")))
                .isEqualTo(ErrorCode.RENT_ALREADY_CLOSED);
    }

    // §7.3: неизвестное сообщение → INTERNAL_ERROR (500).
    @Test
    void unknownMessageFallsBackToInternalError() {
        assertThat(ErrorTranslatorSupport.translatePlpgsql(
                ErrorTranslatorSupport.psqlDataAccess("ERROR: division by zero")))
                .isEqualTo(ErrorCode.INTERNAL_ERROR);
    }

    private static void assertCode(String databaseMessage, ErrorCode expected) {
        assertThat(ErrorTranslatorSupport.translatePlpgsql(
                ErrorTranslatorSupport.psqlDataAccess(databaseMessage)))
                .as("сообщение БД: %s", databaseMessage)
                .isEqualTo(expected);
    }
}
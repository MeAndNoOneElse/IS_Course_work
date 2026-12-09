package ru.itmo.is.common.persistence;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.stereotype.Component;

import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;

/**
 * Бизнес-время из PostgreSQL ({@code LOCALTIMESTAMP}) на том же соединении/транзакции
 * (PLAYBOOK §5.7, M-08R, M-18). Только отображение и значения, записываемые в БД.
 */
@Component
public class DbClock {

    @PersistenceContext
    private EntityManager entityManager;

    public LocalDateTime now() {
        Object value = entityManager.createNativeQuery("SELECT LOCALTIMESTAMP").getSingleResult();
        return toLocalDateTime(value);
    }

    private static LocalDateTime toLocalDateTime(Object value) {
        if (value instanceof LocalDateTime localDateTime) {
            return localDateTime;
        }
        if (value instanceof Timestamp timestamp) {
            return timestamp.toLocalDateTime();
        }
        if (value instanceof OffsetDateTime offsetDateTime) {
            return offsetDateTime.toLocalDateTime();
        }
        if (value instanceof Instant instant) {
            return LocalDateTime.ofInstant(instant, java.time.ZoneOffset.UTC);
        }
        throw new IllegalStateException("Не удалось прочитать LOCALTIMESTAMP: " + value);
    }
}
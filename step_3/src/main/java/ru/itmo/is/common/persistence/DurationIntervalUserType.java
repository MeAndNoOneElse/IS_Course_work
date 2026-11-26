package ru.itmo.is.common.persistence;

import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.type.descriptor.WrapperOptions;
import org.hibernate.usertype.UserType;

import java.io.Serializable;
import java.lang.reflect.Constructor;
import java.lang.reflect.Method;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Duration;
import java.util.Objects;

/**
 * Маппинг PostgreSQL {@code interval} ↔ {@link Duration} (PLAYBOOK §5.3, fallback M-09R).
 *
 * <p>Штатный Hibernate {@code INTERVAL_SECOND} для PostgreSQL учитывает только
 * дни/часы/минуты/секунды и теряет годы/месяцы ({@code INTERVAL '2 years'} → 0 дней).
 * Этот тип читает {@code PGInterval} и переводит годы/месяцы в секунды по тем же правилам,
 * что и PostgreSQL {@code extract(epoch)}: год = 365.25 суток, месяц = 30 суток.
 * Драйвер подключён как {@code runtimeOnly}, поэтому {@code PGInterval} используется рефлексией.
 */
public class DurationIntervalUserType implements UserType<Duration> {

    private static final double SECONDS_PER_DAY = 86_400.0;
    private static final double SECONDS_PER_YEAR = 365.25 * SECONDS_PER_DAY;
    private static final double SECONDS_PER_MONTH = 30.0 * SECONDS_PER_DAY;
    private static final long NANOS_PER_SECOND = 1_000_000_000L;

    private static final Class<?> PG_INTERVAL_CLASS;
    private static final Constructor<?> PG_INTERVAL_CONSTRUCTOR;
    private static final Method GET_YEARS;
    private static final Method GET_MONTHS;
    private static final Method GET_DAYS;
    private static final Method GET_HOURS;
    private static final Method GET_MINUTES;
    private static final Method GET_SECONDS;
    private static final Method GET_MICRO_SECONDS;

    static {
        try {
            PG_INTERVAL_CLASS = Class.forName("org.postgresql.util.PGInterval");
            PG_INTERVAL_CONSTRUCTOR = PG_INTERVAL_CLASS.getConstructor(
                    int.class, int.class, int.class, int.class, int.class, double.class);
            GET_YEARS = PG_INTERVAL_CLASS.getMethod("getYears");
            GET_MONTHS = PG_INTERVAL_CLASS.getMethod("getMonths");
            GET_DAYS = PG_INTERVAL_CLASS.getMethod("getDays");
            GET_HOURS = PG_INTERVAL_CLASS.getMethod("getHours");
            GET_MINUTES = PG_INTERVAL_CLASS.getMethod("getMinutes");
            GET_SECONDS = PG_INTERVAL_CLASS.getMethod("getSeconds");
            GET_MICRO_SECONDS = PG_INTERVAL_CLASS.getMethod("getMicroSeconds");
        } catch (ReflectiveOperationException exception) {
            throw new ExceptionInInitializerError(exception);
        }
    }

    @Override
    public int getSqlType() {
        return Types.OTHER;
    }

    @Override
    public Class<Duration> returnedClass() {
        return Duration.class;
    }

    @Override
    public boolean equals(Duration first, Duration second) {
        return Objects.equals(first, second);
    }

    @Override
    public int hashCode(Duration value) {
        return value == null ? 0 : value.hashCode();
    }

    @Override
    public Duration nullSafeGet(ResultSet resultSet, int position,
                                SharedSessionContractImplementor session, Object owner) throws SQLException {
        return toDuration(resultSet.getObject(position));
    }

    @Override
    public Duration nullSafeGet(ResultSet resultSet, int position, WrapperOptions options) throws SQLException {
        return toDuration(resultSet.getObject(position));
    }

    @Override
    public void nullSafeSet(PreparedStatement statement, Duration value, int index,
                            SharedSessionContractImplementor session) throws SQLException {
        write(statement, value, index);
    }

    @Override
    public void nullSafeSet(PreparedStatement statement, Duration value, int index,
                            WrapperOptions options) throws SQLException {
        write(statement, value, index);
    }

    @Override
    public Duration deepCopy(Duration value) {
        return value;
    }

    @Override
    public boolean isMutable() {
        return false;
    }

    @Override
    public Serializable disassemble(Duration value) {
        return value;
    }

    @Override
    public Duration assemble(Serializable cached, Object owner) {
        return (Duration) cached;
    }

    private static void write(PreparedStatement statement, Duration value, int index) throws SQLException {
        if (value == null) {
            statement.setNull(index, Types.OTHER);
            return;
        }
        long totalSeconds = value.getSeconds();
        long days = totalSeconds / 86_400L;
        long remainder = totalSeconds % 86_400L;
        int hours = (int) (remainder / 3_600L);
        remainder %= 3_600L;
        int minutes = (int) (remainder / 60L);
        double seconds = (remainder % 60L) + (value.getNano() / (double) NANOS_PER_SECOND);
        try {
            Object interval = PG_INTERVAL_CONSTRUCTOR.newInstance(
                    0, 0, (int) days, hours, minutes, seconds);
            statement.setObject(index, interval);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Не удалось записать interval", exception);
        }
    }

    private static Duration toDuration(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof Duration duration) {
            return duration;
        }
        try {
            Object interval = PG_INTERVAL_CLASS.isInstance(value)
                    ? value
                    : PG_INTERVAL_CLASS.getConstructor(String.class).newInstance(value.toString());
            int years = (int) GET_YEARS.invoke(interval);
            int months = (int) GET_MONTHS.invoke(interval);
            int days = (int) GET_DAYS.invoke(interval);
            int hours = (int) GET_HOURS.invoke(interval);
            int minutes = (int) GET_MINUTES.invoke(interval);
            double seconds = (double) GET_SECONDS.invoke(interval);
            int microSeconds = (int) GET_MICRO_SECONDS.invoke(interval);

            long totalMonths = years * 12L + months;
            long wholeYears = totalMonths / 12;
            long remainingMonths = totalMonths % 12;
            double totalSeconds = wholeYears * SECONDS_PER_YEAR
                    + remainingMonths * SECONDS_PER_MONTH
                    + days * SECONDS_PER_DAY
                    + hours * 3_600.0
                    + minutes * 60.0
                    + seconds
                    + microSeconds / 1_000_000.0;

            long whole = (long) Math.floor(totalSeconds);
            long nanos = Math.round((totalSeconds - whole) * NANOS_PER_SECOND);
            if (nanos >= NANOS_PER_SECOND) {
                whole += nanos / NANOS_PER_SECOND;
                nanos %= NANOS_PER_SECOND;
            }
            return Duration.ofSeconds(whole, nanos);
        } catch (ReflectiveOperationException exception) {
            throw new IllegalStateException("Не удалось прочитать interval: " + value, exception);
        }
    }
}
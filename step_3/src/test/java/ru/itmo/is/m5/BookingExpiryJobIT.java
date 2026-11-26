package ru.itmo.is.m5;

import org.junit.jupiter.api.Test;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.test.util.ReflectionTestUtils;
import ru.itmo.is.support.AbstractIntegrationTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Covers PLAYBOOK §9/M5 (компенсация №2), C-08, Module M5.
 *
 * <p>Задача {@code BookingExpiryJob.expireBooked()} вызывает {@code releaseOrphanBooked()}:
 * снимает {@code booked} только с предметов, у которых нет броней с {@code bookingEnd > now},
 * и не трогает прочие состояния.
 *
 * <p>Вызов выполняется по имени бина/метода ({@code BookingExpiryJob#expireBooked()},
 * §8.6): на момент написания теста класс ещё не существует (TDD), поэтому прямого импорта
 * нет; после реализации M5 тест проверяет ровно контрактное поведение.
 */
class BookingExpiryJobIT extends AbstractIntegrationTest {

    @Autowired
    private ApplicationContext applicationContext;

    // Covers компенсацию №2: снимает booked там, где не осталось будущих броней.
    @Test
    void expireBookedReleasesOrphansOnly() {
        long orphanWithPastBooking = createItem(205.0);
        jdbc().update("INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                + "VALUES (3, ?, LOCALTIMESTAMP - INTERVAL '5 hours', "
                + "LOCALTIMESTAMP - INTERVAL '1 hour', 1000.0)", orphanWithPastBooking);

        long orphanWithoutBookings = createItem(206.0);
        jdbc().update("UPDATE inventory SET state = 'booked' WHERE id = ?", orphanWithoutBookings);

        long withFutureBooking = createItem(207.0);
        jdbc().update("INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                + "VALUES (3, ?, LOCALTIMESTAMP + INTERVAL '2 days', "
                + "LOCALTIMESTAMP + INTERVAL '2 days 4 hours', 1000.0)", withFutureBooking);
        jdbc().update("INSERT INTO booking (clientid, inventoryid, bookingstart, bookingend, bookingprice) "
                + "VALUES (3, ?, LOCALTIMESTAMP - INTERVAL '5 hours', "
                + "LOCALTIMESTAMP - INTERVAL '1 hour', 1000.0)", withFutureBooking);

        assertThat(state(orphanWithPastBooking)).isEqualTo("booked");
        assertThat(state(withFutureBooking)).isEqualTo("booked");

        runExpiryJob();

        assertThat(state(orphanWithPastBooking))
                .as("прошедшая бронь не удерживает booked")
                .isEqualTo("available");
        assertThat(state(orphanWithoutBookings))
                .as("booked без броней → available")
                .isEqualTo("available");
        assertThat(state(withFutureBooking))
                .as("осталась будущая бронь → booked")
                .isEqualTo("booked");
        assertThat(state(2L)).as("booking 1 в будущем → booked").isEqualTo("booked");
    }

    // Covers компенсацию №2: меняются только предметы в состоянии booked.
    @Test
    void expireBookedDoesNotTouchOtherStates() {
        long rented = createItem(208.0);
        jdbc().update("UPDATE inventory SET state = 'rented' WHERE id = ?", rented);

        long needsRepair = createItem(209.0);
        jdbc().update("UPDATE inventory SET state = 'needs_repair', condition = 'damaged' WHERE id = ?", needsRepair);

        runExpiryJob();

        assertThat(state(rented)).isEqualTo("rented");
        assertThat(state(needsRepair)).isEqualTo("needs_repair");
        assertThat(state(1L)).as("inventory 1 в аренде").isEqualTo("rented");
        assertThat(state(4L)).isEqualTo("needs_repair");
    }

    private void runExpiryJob() {
        Object job;
        try {
            job = applicationContext.getBean("bookingExpiryJob");
        } catch (BeansException exception) {
            throw new AssertionError("Бин bookingExpiryJob не найден: M5 должен реализовать "
                    + "@Service BookingExpiryJob с методом expireBooked() (PLAYBOOK §8.6)", exception);
        }
        ReflectionTestUtils.invokeMethod(job, "expireBooked");
    }

    private long createItem(double size) {
        return jdbc().queryForObject(
                "INSERT INTO inventory (type, size, state, condition, bookingpercent) "
                        + "VALUES (1, ?, 'available', 'good', 0.0) RETURNING id", Long.class, (float) size);
    }

    private String state(long inventoryId) {
        return jdbc().queryForObject("SELECT state::text FROM inventory WHERE id = ?", String.class, inventoryId);
    }
}
package ru.itmo.is.booking.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.booking.domain.Booking;

import java.time.LocalDateTime;

public interface BookingRepository extends JpaRepository<Booking, Long>,
        JpaSpecificationExecutor<Booking> {

    @Query("""
            select count(b) > 0 from Booking b
            where b.inventoryId = :inventoryId
              and b.bookingStart < :endPlusBuffer
              and b.bookingEnd > :startMinusBuffer
            """)
    boolean hasOverlap(@Param("inventoryId") long inventoryId,
                       @Param("startMinusBuffer") LocalDateTime startMinusBuffer,
                       @Param("endPlusBuffer") LocalDateTime endPlusBuffer);

    /** Бизнес-время — БД: «есть ли будущая бронь». */
    @Query("""
            select count(b) > 0 from Booking b
            where b.inventoryId = :inventoryId and b.bookingEnd > CURRENT_TIMESTAMP
            """)
    boolean existsFutureBooking(@Param("inventoryId") long inventoryId);

    /** Бизнес-время — БД: «бронь уже началась». */
    @Query("""
            select count(b) > 0 from Booking b
            where b.id = :bookingId and b.bookingStart <= CURRENT_TIMESTAMP
            """)
    boolean isStarted(@Param("bookingId") long bookingId);
}
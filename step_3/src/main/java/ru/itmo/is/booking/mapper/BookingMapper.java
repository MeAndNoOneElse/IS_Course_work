package ru.itmo.is.booking.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.booking.domain.Booking;
import ru.itmo.is.booking.web.dto.BookingResponse;
import ru.itmo.is.common.api.BookingStatusApi;
import ru.itmo.is.inventory.repository.PlacementRow;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;

/** Маппер брони (PLAYBOOK §8.4, D-26). */
@Component
public class BookingMapper {

    public BookingResponse toResponse(Booking booking, String clientName, String typeName, Float size,
                                      PlacementRow placement, LocalDateTime now) {
        BigDecimal price = booking.getBookingPrice() == null
                ? null
                : BigDecimal.valueOf(booking.getBookingPrice()).setScale(2, RoundingMode.HALF_UP);
        return new BookingResponse(
                booking.getId(),
                booking.getClientId(),
                clientName,
                booking.getInventoryId(),
                typeName,
                size,
                placement == null ? null : placement.spotId(),
                placement == null ? null : placement.spotAddress(),
                booking.getBookingStart(),
                booking.getBookingEnd(),
                price,
                status(booking, now));
    }

    private static BookingStatusApi status(Booking booking, LocalDateTime now) {
        if (booking.getBookingStart().isAfter(now)) {
            return BookingStatusApi.UPCOMING;
        }
        if (booking.getBookingEnd().isAfter(now)) {
            return BookingStatusApi.ACTIVE;
        }
        return BookingStatusApi.FINISHED;
    }
}
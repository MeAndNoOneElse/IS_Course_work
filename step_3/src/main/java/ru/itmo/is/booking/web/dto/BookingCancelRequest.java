package ru.itmo.is.booking.web.dto;

import jakarta.validation.constraints.Size;

/** Отмена бронирования сотрудником (fixes round-3 #4). Сообщение клиенту опционально. */
public record BookingCancelRequest(@Size(max = 500, message = "не должно превышать 500 символов")
                                   String message) {
}

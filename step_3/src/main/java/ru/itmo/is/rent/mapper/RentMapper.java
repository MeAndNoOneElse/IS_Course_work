package ru.itmo.is.rent.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.RentStateApi;
import ru.itmo.is.common.db.RentStateDb;
import ru.itmo.is.rent.domain.Rent;
import ru.itmo.is.rent.web.dto.RentResponse;

import java.time.LocalDateTime;

/** Маппер аренды (PLAYBOOK §8.4, AC-RNT-6). */
@Component
public class RentMapper {

    public RentResponse toResponse(Rent rent, String clientName, String employeeName,
                                   String typeName, Float size, String spotAddress,
                                   LocalDateTime now) {
        LocalDateTime dueAt = rent.getStartAt().plus(rent.getDuration());
        int durationHours = (int) rent.getDuration().toHours();
        return new RentResponse(
                rent.getId(),
                rent.getClientId(),
                clientName,
                rent.getInventoryId(),
                typeName,
                size,
                rent.getEmployeeId(),
                employeeName,
                rent.getSpotId(),
                spotAddress,
                durationHours,
                state(rent, now),
                rent.getStartAt(),
                dueAt,
                rent.getPrice());
    }

    public RentStateApi state(Rent rent, LocalDateTime now) {
        if (rent.getState() == RentStateDb.completed) {
            return RentStateApi.COMPLETED;
        }
        if (rent.getState() == RentStateDb.overdue
                || now.isAfter(rent.getStartAt().plus(rent.getDuration()))) {
            return RentStateApi.OVERDUE;
        }
        return RentStateApi.ACTIVE;
    }
}
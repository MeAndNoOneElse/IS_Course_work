package ru.itmo.is.notification.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.notification.repository.NotificationRow;
import ru.itmo.is.notification.web.dto.NotificationResponse;

/** Маппер уведомления (PLAYBOOK §8.4). */
@Component
public class NotificationMapper {

    public NotificationResponse toResponse(NotificationRow row) {
        return new NotificationResponse(
                row.getId(),
                row.getMessage(),
                row.getCreatedAt(),
                row.isRead(),
                row.getReadAt());
    }
}
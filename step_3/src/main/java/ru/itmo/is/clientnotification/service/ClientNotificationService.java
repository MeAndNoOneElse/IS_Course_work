package ru.itmo.is.clientnotification.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.clientnotification.domain.ClientNotification;
import ru.itmo.is.clientnotification.repository.ClientNotificationRepository;
import ru.itmo.is.clientnotification.web.dto.ClientNotificationResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.persistence.DbClock;

import java.util.Objects;

/** Уведомления клиенту (fixes round-3 #4). */
@Service
public class ClientNotificationService {

    private final ClientNotificationRepository repository;
    private final DbClock dbClock;

    public ClientNotificationService(ClientNotificationRepository repository, DbClock dbClock) {
        this.repository = repository;
        this.dbClock = dbClock;
    }

    /**
     * Уведомление клиенту об отмене его брони сотрудником. Вызывается перед
     * удалением брони в той же транзакции (fixes round-3 #4).
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void createBookingCancelled(Long clientId, String typeName, String startLabel,
                                       String message) {
        ClientNotification notification = new ClientNotification();
        notification.setClientId(clientId);
        notification.setMessage(buildMessage(typeName, startLabel, message));
        notification.setCreatedAt(dbClock.now());
        repository.save(notification);
    }

    @Transactional(readOnly = true)
    public Page<ClientNotificationResponse> list(Long clientId, Boolean unreadOnly,
                                                 Pageable pageable) {
        Page<ClientNotification> page = Boolean.TRUE.equals(unreadOnly)
                ? repository.findByClientIdAndRead(clientId, false, pageable)
                : repository.findByClientId(clientId, pageable);
        return page.map(this::toResponse);
    }

    @Transactional
    public void markRead(long id, Long clientId) {
        ClientNotification notification = repository.findByIdAndClientId(id, clientId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND, "Уведомление не найдено"));
        if (!notification.isRead()) {
            notification.setRead(true);
            notification.setReadAt(dbClock.now());
            repository.save(notification);
        }
    }

    private static String buildMessage(String typeName, String startLabel, String message) {
        String base = "Сотрудник отменил вашу бронь на \"" + typeName + "\" (" + startLabel + ")";
        String trimmed = message == null ? "" : message.trim();
        return trimmed.isEmpty() ? base : base + ". Сообщение: " + trimmed;
    }

    private ClientNotificationResponse toResponse(ClientNotification notification) {
        return new ClientNotificationResponse(
                notification.getId(),
                notification.getMessage(),
                notification.isRead(),
                notification.getCreatedAt(),
                notification.getReadAt());
    }
}

package ru.itmo.is.notification.service;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.notification.domain.AddressTo;
import ru.itmo.is.notification.mapper.NotificationMapper;
import ru.itmo.is.notification.repository.AddressToRepository;
import ru.itmo.is.notification.repository.NotificationRepository;
import ru.itmo.is.notification.repository.NotificationRow;
import ru.itmo.is.notification.web.dto.NotificationResponse;
import ru.itmo.is.notification.web.dto.UnreadCountResponse;

/** FR-NTF-1…FR-NTF-3 (PLAYBOOK §9/M7). */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AddressToRepository addressToRepository;
    private final NotificationMapper notificationMapper;
    private final DbClock dbClock;

    public NotificationService(NotificationRepository notificationRepository,
                               AddressToRepository addressToRepository,
                               NotificationMapper notificationMapper,
                               DbClock dbClock) {
        this.notificationRepository = notificationRepository;
        this.addressToRepository = addressToRepository;
        this.notificationMapper = notificationMapper;
        this.dbClock = dbClock;
    }

    /** FR-NTF-1. */
    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(boolean unreadOnly, Pageable pageable,
                                                   AppPrincipal principal) {
        Page<NotificationRow> page = notificationRepository.findForEmployee(
                principal.id(), unreadOnly, pageable);
        return PageResponse.of(page.map(notificationMapper::toResponse));
    }

    /** FR-NTF-2. */
    @Transactional(readOnly = true)
    public UnreadCountResponse unreadCount(AppPrincipal principal) {
        return new UnreadCountResponse(
                addressToRepository.countByEmployeeIdAndIsReadFalse(principal.id()));
    }

    /** FR-NTF-3, идемпотентно. */
    @Transactional
    public void markRead(long notificationId, AppPrincipal principal) {
        AddressTo address = addressToRepository
                .findByEmployeeIdAndNotificationId(principal.id(), notificationId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND,
                        "Уведомление не найдено"));
        if (!address.isRead()) {
            address.setRead(true);
            address.setReadAt(dbClock.now());
            addressToRepository.save(address);
        }
    }
}
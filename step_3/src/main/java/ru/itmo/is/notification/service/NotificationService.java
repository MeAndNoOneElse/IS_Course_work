package ru.itmo.is.notification.service;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.DbClock;
import ru.itmo.is.common.security.AppPrincipal;
import ru.itmo.is.common.web.PageResponse;
import ru.itmo.is.employee.domain.Employee;
import ru.itmo.is.employee.repository.EmployeeRepository;
import ru.itmo.is.notification.domain.AddressTo;
import ru.itmo.is.notification.domain.Notification;
import ru.itmo.is.notification.mapper.NotificationMapper;
import ru.itmo.is.notification.repository.AddressToRepository;
import ru.itmo.is.notification.repository.NotificationRepository;
import ru.itmo.is.notification.repository.NotificationRow;
import ru.itmo.is.notification.web.dto.NotificationCreateRequest;
import ru.itmo.is.notification.web.dto.NotificationResponse;
import ru.itmo.is.notification.web.dto.UnreadCountResponse;

import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/** FR-NTF-1 ... FR-NTF-5 (P0 + P1, PLAYBOOK §9/M7 and §14.7/M11). */
@Service
public class NotificationService {

    private final NotificationRepository notificationRepository;
    private final AddressToRepository addressToRepository;
    private final EmployeeRepository employeeRepository;
    private final NotificationMapper notificationMapper;
    private final DbClock dbClock;

    @PersistenceContext
    private EntityManager entityManager;

    public NotificationService(NotificationRepository notificationRepository,
                               AddressToRepository addressToRepository,
                               EmployeeRepository employeeRepository,
                               NotificationMapper notificationMapper,
                               DbClock dbClock) {
        this.notificationRepository = notificationRepository;
        this.addressToRepository = addressToRepository;
        this.employeeRepository = employeeRepository;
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

    /** FR-NTF-4: one bulk update, idempotent. */
    @Transactional
    public void markAllRead(AppPrincipal principal) {
        addressToRepository.markAllRead(principal.id(), dbClock.now());
    }

    /** FR-NTF-5. */
    @Transactional
    public NotificationResponse create(NotificationCreateRequest request) {
        List<Long> employeeIds = request.employeeIds();
        if (employeeIds == null || employeeIds.isEmpty()) {
            throw validationError("employeeIds", "Список получателей обязателен");
        }
        if (employeeIds.stream().anyMatch(Objects::isNull)) {
            throw validationError("employeeIds", "employeeIds не должен содержать null");
        }
        if (employeeIds.size() != new HashSet<>(employeeIds).size()) {
            throw validationError("employeeIds", "employeeIds не должен содержать дубликаты");
        }
        if (request.message() == null || request.message().isBlank()) {
            throw validationError("message", "Сообщение обязательно");
        }

        Set<Long> existingIds = employeeRepository.findAllByIdIn(employeeIds).stream()
                .map(Employee::getId)
                .collect(Collectors.toSet());
        List<Long> missingIds = employeeIds.stream()
                .filter(employeeId -> !existingIds.contains(employeeId))
                .toList();
        if (!missingIds.isEmpty()) {
            throw new ApiException(ErrorCode.NOT_FOUND,
                    "Сотрудники не найдены: " + missingIds);
        }

        Notification notification = new Notification();
        notification.setMessage(request.message());
        Notification saved = notificationRepository.saveAndFlush(notification);
        entityManager.refresh(saved);

        for (Long employeeId : employeeIds) {
            AddressTo address = new AddressTo();
            address.setEmployeeId(employeeId);
            address.setNotificationId(saved.getId());
            address.setRead(false);
            address.setReadAt(null);
            addressToRepository.save(address);
        }
        addressToRepository.flush();

        return notificationMapper.toResponse(saved, false, null);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}
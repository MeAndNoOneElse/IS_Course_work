package ru.itmo.is.notification.repository;

import org.springframework.beans.factory.annotation.Value;

import java.time.LocalDateTime;

/** Проекция строки уведомления для текущего сотрудника (PLAYBOOK §5.5.2, M-04R). */
public interface NotificationRow {

    Long getId();

    String getMessage();

    LocalDateTime getCreatedAt();

    @Value("#{target.isRead}")
    boolean isRead();

    LocalDateTime getReadAt();
}
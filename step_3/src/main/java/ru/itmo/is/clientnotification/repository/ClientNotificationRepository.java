package ru.itmo.is.clientnotification.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.clientnotification.domain.ClientNotification;

import java.util.List;
import java.util.Optional;

public interface ClientNotificationRepository extends JpaRepository<ClientNotification, Long> {

    Page<ClientNotification> findByClientId(Long clientId, Pageable pageable);

    /**
     * fixes round-3 #6-style фильтр непрочитанных: unreadOnly=true → только IsRead=false.
     * Булев флаг передаётся из сервиса (null = без фильтра).
     */
    Page<ClientNotification> findByClientIdAndRead(Long clientId, boolean read, Pageable pageable);

    List<ClientNotification> findByClientIdOrderByCreatedAtDesc(Long clientId);

    Optional<ClientNotification> findByIdAndClientId(Long id, Long clientId);

    long countByClientIdAndRead(Long clientId, boolean read);
}

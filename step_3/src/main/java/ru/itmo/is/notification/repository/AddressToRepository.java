package ru.itmo.is.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.notification.domain.AddressTo;

import java.time.LocalDateTime;
import java.util.Optional;

public interface AddressToRepository extends JpaRepository<AddressTo, Long> {

    Optional<AddressTo> findByEmployeeIdAndNotificationId(long employeeId, long notificationId);

    long countByEmployeeIdAndIsReadFalse(long employeeId);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update AddressTo a set a.isRead = true, a.readAt = :readAt "
            + "where a.employeeId = :employeeId and a.isRead = false")
    int markAllRead(@Param("employeeId") long employeeId, @Param("readAt") LocalDateTime readAt);
}
package ru.itmo.is.notification.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.notification.domain.AddressTo;

import java.util.Optional;

public interface AddressToRepository extends JpaRepository<AddressTo, Long> {

    Optional<AddressTo> findByEmployeeIdAndNotificationId(long employeeId, long notificationId);

    long countByEmployeeIdAndIsReadFalse(long employeeId);
}
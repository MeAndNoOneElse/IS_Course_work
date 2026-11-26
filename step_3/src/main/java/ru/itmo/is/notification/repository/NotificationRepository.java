package ru.itmo.is.notification.repository;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.notification.domain.Notification;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query(value = """
            SELECT n.id AS id, n.message AS message, n.createdat AS "createdAt",
                   a.isread AS "isRead", a.readat AS "readAt"
            FROM notification n
            JOIN addressto a ON a.notificationid = n.id
            WHERE a.employeeid = :employeeId
              AND (:unreadOnly = FALSE OR a.isread = FALSE)
            ORDER BY n.createdat DESC, n.id DESC
            """,
            countQuery = """
            SELECT COUNT(*) FROM notification n
            JOIN addressto a ON a.notificationid = n.id
            WHERE a.employeeid = :employeeId
              AND (:unreadOnly = FALSE OR a.isread = FALSE)
            """,
            nativeQuery = true)
    Page<NotificationRow> findForEmployee(@Param("employeeId") long employeeId,
                                          @Param("unreadOnly") boolean unreadOnly,
                                          Pageable pageable);
}
package ru.itmo.is.client.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.employee.domain.Client;

import java.util.Optional;

public interface ClientHistoryRepository extends Repository<Client, Long> {

    @Query(value = """
            SELECT
              (SELECT COUNT(*) FROM rent r WHERE r.clientid = :clientId)                  AS "rentsCount",
              (SELECT COUNT(*) FROM rent r WHERE r.clientid = :clientId
                   AND r.state = 'completed')                                             AS "completedRents",
              (SELECT COUNT(*) FROM rent r WHERE r.clientid = :clientId AND r.state = 'active'
                   AND r.startat + r.duration < CURRENT_TIMESTAMP)                        AS "overdueRents",
              (SELECT COUNT(DISTINCT rr.id) FROM repairrequest rr
                   JOIN rent r ON r.inventoryid = rr.inventoryid
                   WHERE r.clientid = :clientId)                                          AS "damagesCount",
              (SELECT COALESCE(SUM(b.bookingprice), 0)::numeric FROM booking b
                   WHERE b.clientid = :clientId AND b.bookingstart <= CURRENT_TIMESTAMP)  AS "totalSpent",
              (SELECT MAX(r.startat) FROM rent r WHERE r.clientid = :clientId)            AS "lastRentAt"
            FROM client c
            WHERE c.id = :clientId
            """, nativeQuery = true)
    Optional<ClientHistoryRow> history(@Param("clientId") long clientId);
}
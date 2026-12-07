package ru.itmo.is.transfer.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.transfer.domain.Transfer;

import java.util.Collection;
import java.util.List;

public interface TransferRepository extends JpaRepository<Transfer, Long>,
        JpaSpecificationExecutor<Transfer> {

    List<Transfer> findAllByIdIn(Collection<Long> ids);

    boolean existsBySenderSpotIdOrRecipientSpotId(long senderSpotId, long recipientSpotId);

    /** fixes round-3 #15: средняя цена исторических перевозок по маршруту (без отмен). */
    @Query(value = """
            SELECT AVG(t.price) FROM transfer t
            WHERE t.senderspotid = :senderSpotId AND t.recipientspotid = :recipientSpotId
              AND t.status <> 'cancelled'
            """, nativeQuery = true)
    java.math.BigDecimal averageRoutePrice(@Param("senderSpotId") Long senderSpotId,
                                           @Param("recipientSpotId") Long recipientSpotId);

    /** fixes round-3 #15: средние цены перевозок по всем маршрутам (батч, без N+1). */
    @Query(value = """
            SELECT t.senderspotid, t.recipientspotid, AVG(t.price)
            FROM transfer t
            WHERE t.status <> 'cancelled'
            GROUP BY t.senderspotid, t.recipientspotid
            """, nativeQuery = true)
    List<Object[]> averageRoutePrices();
}
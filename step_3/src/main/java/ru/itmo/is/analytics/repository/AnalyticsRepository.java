package ru.itmo.is.analytics.repository;

import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.inventory.domain.Inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Агрегаты dashboard (PLAYBOOK §5.5.1, D-ANL). */
public interface AnalyticsRepository extends Repository<Inventory, Long> {

    @Query(value = """
            SELECT COALESCE(SUM(b.bookingprice), 0)::numeric FROM booking b
            WHERE b.bookingstart >= :from AND b.bookingstart < :toExclusive
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = b.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    BigDecimal sumBookingRevenue(@Param("from") LocalDateTime from,
                                 @Param("toExclusive") LocalDateTime toExclusive,
                                 @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COALESCE(SUM(p.price), 0)::numeric FROM purchase p
            WHERE p.date >= :fromDate AND p.date <= :toDate
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = p.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    BigDecimal sumPurchases(@Param("fromDate") LocalDate fromDate,
                            @Param("toDate") LocalDate toDate,
                            @Param("spotId") Long spotId);

    /** Оплата по закрываемым арендам (fixes #16/#5). */
    @Query(value = """
            SELECT COALESCE(SUM(r.price), 0)::numeric FROM rent r
            WHERE r.price IS NOT NULL AND r.completedat >= :from AND r.completedat < :toExclusive
              AND (:spotId IS NULL OR r.spotid = :spotId)
            """, nativeQuery = true)
    BigDecimal sumRentRevenue(@Param("from") LocalDateTime from,
                              @Param("toExclusive") LocalDateTime toExclusive,
                              @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COALESCE(SUM(rr.price), 0)::numeric FROM repairrequest rr
            WHERE rr.status = 'completed' AND rr.completedat >= :from AND rr.completedat < :toExclusive
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = rr.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    BigDecimal sumCompletedRepairs(@Param("from") LocalDateTime from,
                                   @Param("toExclusive") LocalDateTime toExclusive,
                                   @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM rent r
            WHERE r.startat >= :from AND r.startat < :toExclusive
              AND (:spotId IS NULL OR r.spotid = :spotId)
            """, nativeQuery = true)
    long countRents(@Param("from") LocalDateTime from,
                    @Param("toExclusive") LocalDateTime toExclusive,
                    @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM booking b
            WHERE b.bookingstart >= :from AND b.bookingstart < :toExclusive
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = b.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    long countBookings(@Param("from") LocalDateTime from,
                       @Param("toExclusive") LocalDateTime toExclusive,
                       @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM rent r
            WHERE r.startat + r.duration >= :from AND r.startat + r.duration < :toExclusive
              AND (:spotId IS NULL OR r.spotid = :spotId)
            """, nativeQuery = true)
    long countReturns(@Param("from") LocalDateTime from,
                      @Param("toExclusive") LocalDateTime toExclusive,
                      @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM repairrequest rr
            WHERE rr.createdat >= :from AND rr.createdat < :toExclusive
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = rr.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    long countDamages(@Param("from") LocalDateTime from,
                      @Param("toExclusive") LocalDateTime toExclusive,
                      @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM writeoff w
            WHERE w.date >= :fromDate AND w.date <= :toDate
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = w.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    long countWriteOffs(@Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM purchase p
            WHERE p.date >= :fromDate AND p.date <= :toDate
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = p.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    long countPurchases(@Param("fromDate") LocalDate fromDate,
                        @Param("toDate") LocalDate toDate,
                        @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM repairrequest rr
            WHERE rr.status = 'completed' AND rr.completedat >= :from AND rr.completedat < :toExclusive
              AND (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = rr.inventoryid AND s.spotid = :spotId))
            """, nativeQuery = true)
    long countRepairs(@Param("from") LocalDateTime from,
                      @Param("toExclusive") LocalDateTime toExclusive,
                      @Param("spotId") Long spotId);

    @Query(value = """
            SELECT COUNT(*) FROM transfer t
            WHERE (:spotId IS NULL OR t.senderspotid = :spotId OR t.recipientspotid = :spotId)
            """, nativeQuery = true)
    long countTransfers(@Param("spotId") Long spotId);

    @Query(value = """
            SELECT COALESCE(100.0 * COUNT(*) FILTER (WHERE i.state = 'rented')
                            / NULLIF(COUNT(*), 0), 0)::numeric(10,2)
            FROM inventory i
            WHERE (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                   WHERE s.inventoryid = i.id AND s.spotid = :spotId))
            """, nativeQuery = true)
    BigDecimal utilizationPercent(@Param("spotId") Long spotId);

    @Query(value = """
            SELECT i.type AS "typeId", it.name AS "typeName", i.size AS "size",
                   COUNT(*) AS "total",
                   COUNT(*) FILTER (WHERE i.state = 'rented')                      AS "rented",
                   COUNT(*) FILTER (WHERE i.state = 'available')                   AS "available",
                   COUNT(*) FILTER (WHERE i.state IN ('needs_repair','in_repair')) AS "needsRepair",
                   COUNT(*) FILTER (WHERE i.state = 'written_off')                 AS "writtenOff"
            FROM inventory i JOIN inventorytype it ON it.id = i.type
            WHERE (:spotId IS NULL OR EXISTS (SELECT 1 FROM instock s
                    WHERE s.inventoryid = i.id AND s.spotid = :spotId))
              AND (:typeId IS NULL OR i.type = :typeId)
            GROUP BY i.type, it.name, i.size
            ORDER BY it.name ASC, i.size ASC
            """, nativeQuery = true)
    List<InventoryReportRow> inventoryReport(@Param("spotId") Long spotId,
                                             @Param("typeId") Long typeId);

    @Query(value = """
            SELECT d.inventorytype AS "typeId", d.size AS "size", d.spotid AS "spotId",
                   COALESCE(SUM(d.amount), 0) AS "amount"
            FROM demandforecast d
            WHERE d.forecastdate >= :fromDate AND d.forecastdate <= :toDate
              AND (:spotId IS NULL OR d.spotid = :spotId)
            GROUP BY d.inventorytype, d.size, d.spotid
            ORDER BY d.inventorytype, d.size, d.spotid
            """, nativeQuery = true)
    List<ForecastAggregateRow> sumForecast(@Param("fromDate") LocalDate fromDate,
                                           @Param("toDate") LocalDate toDate,
                                           @Param("spotId") Long spotId);

    @Query(value = """
            SELECT i.type AS "typeId", i.size AS "size", s.spotid AS "spotId",
                   COUNT(*) AS "available"
            FROM inventory i JOIN instock s ON s.inventoryid = i.id
            WHERE i.state = 'available'
              AND (i.condition IS NULL OR i.condition <> 'damaged')
            GROUP BY i.type, i.size, s.spotid
            """, nativeQuery = true)
    List<AvailableStockRow> availableStock();

    @Query(value = """
            SELECT i.type AS "typeId", i.size AS "size", r.spotid AS "spotId",
                   EXTRACT(ISODOW FROM r.startat)::int AS "isoDow", COUNT(*) AS "rents"
            FROM rent r JOIN inventory i ON i.id = r.inventoryid
            WHERE r.startat >= :from AND r.startat < :to
            GROUP BY i.type, i.size, r.spotid, EXTRACT(ISODOW FROM r.startat)
            """, nativeQuery = true)
    List<DemandHistoryRow> demandHistory(@Param("from") LocalDateTime from,
                                         @Param("to") LocalDateTime to);

    @Query(value = """
            SELECT d.inventorytype AS "typeId", d.size AS "size", d.spotid AS "spotId",
                   COALESCE(SUM(d.amount), 0) AS "amount"
            FROM demandforecast d
            WHERE d.forecastdate >= CURRENT_DATE AND d.forecastdate <= CURRENT_DATE + 3
              AND (:spotId IS NULL OR d.spotid = :spotId)
            GROUP BY d.inventorytype, d.size, d.spotid
            ORDER BY d.inventorytype, d.size, d.spotid
            """, nativeQuery = true)
    List<ForecastAggregateRow> sumForecastCurrent(@Param("spotId") Long spotId);

    /** fixes round-3 #15: средняя длительность аренды пары (часы); null — истории нет. */
    @Query(value = """
            SELECT AVG(EXTRACT(EPOCH FROM r.duration) / 3600.0) FROM rent r
            WHERE r.inventoryid IS NOT NULL
              AND EXISTS (SELECT 1 FROM inventory i
                          WHERE i.id = r.inventoryid AND i.type = :typeId AND i.size = :size)
              AND r.spotid = :spotId
            """, nativeQuery = true)
    Double averageRentDurationHours(@Param("typeId") Long typeId, @Param("size") Float size,
                                    @Param("spotId") Long spotId);

    /** fixes round-3 #15: средняя длительность аренды по всем парам (батч, без N+1). */
    @Query(value = """
            SELECT i.type, i.size, r.spotid,
                   AVG(EXTRACT(EPOCH FROM r.duration) / 3600.0)
            FROM rent r
            JOIN inventory i ON i.id = r.inventoryid
            WHERE r.inventoryid IS NOT NULL
            GROUP BY i.type, i.size, r.spotid
            """, nativeQuery = true)
    List<Object[]> averageRentDurations();
}
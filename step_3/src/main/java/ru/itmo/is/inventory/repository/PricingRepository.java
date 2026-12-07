package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.domain.PricingId;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PricingRepository extends JpaRepository<Pricing, PricingId> {

    List<Pricing> findAllByIdInventoryIdIn(Collection<Long> ids);

    Optional<Pricing> findByIdInventoryIdAndIdSpotId(long inventoryId, long spotId);

    boolean existsByIdSpotId(long spotId);

    @Query(value = """
            SELECT AVG(p.price)::numeric AS "avgPrice",
                   MIN(p.price)::numeric AS "minPrice",
                   MAX(p.price)::numeric AS "maxPrice"
            FROM pricing p JOIN inventory i ON i.id = p.inventoryid
            WHERE p.spotid = :spotId AND i.type = :typeId
              AND (:size IS NULL OR i.size = :size)
            """, nativeQuery = true)
    PriceStatsRow priceStats(@Param("spotId") long spotId,
                             @Param("typeId") long typeId,
                             @Param("size") Float size);

    /** fixes round-3 #15: средний тариф пары (тип, размер) на точке. */
    @Query(value = """
            SELECT AVG(p.price) FROM pricing p
            WHERE p.spotid = :spotId
              AND EXISTS (SELECT 1 FROM inventory i
                          WHERE i.id = p.inventoryid AND i.type = :typeId AND i.size = :size)
            """, nativeQuery = true)
    java.math.BigDecimal averagePairRate(@Param("typeId") long typeId,
                                         @Param("size") Float size,
                                         @Param("spotId") long spotId);

    /** fixes round-3 #15: средние тарифы всех пар на всех точках (батч, без N+1). */
    @Query(value = """
            SELECT i.type, i.size, p.spotid, AVG(p.price)
            FROM pricing p
            JOIN inventory i ON i.id = p.inventoryid
            GROUP BY i.type, i.size, p.spotid
            """, nativeQuery = true)
    List<Object[]> averagePairRates();
}
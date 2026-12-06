package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import ru.itmo.is.common.db.InventoryStateDb;
import ru.itmo.is.inventory.domain.Inventory;

import java.util.Collection;
import java.util.List;

public interface InventoryRepository extends JpaRepository<Inventory, Long>,
        JpaSpecificationExecutor<Inventory> {

    List<Inventory> findAllByIdIn(Collection<Long> ids);

    boolean existsByTypeId(long typeId);

    long countByState(InventoryStateDb state);

    @Query("""
            select distinct i.size from Inventory i, InStock s
            where s.id.inventoryId = i.id and s.id.spotId = :spotId and i.typeId = :typeId
            order by i.size asc
            """)
    List<Float> findDistinctSizes(@Param("spotId") long spotId, @Param("typeId") long typeId);

    @Query("""
            select new ru.itmo.is.inventory.repository.PlacementHeaderRow(s.id.spotId, rs.address)
            from InStock s, RentalSpot rs
            where s.id.spotId = rs.id and s.id.inventoryId = :id
            order by s.id.spotId asc
            """)
    List<PlacementHeaderRow> findPlacementHeader(@Param("id") long id);

    /**
     * Санкционированное исключение из REQ S-6: единственный bulk-UPDATE состояния инвентаря
     * (компенсация №2, REQ §6.3). Бизнес-время — CURRENT_TIMESTAMP БД (M-18).
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query(value = """
            UPDATE inventory SET state = 'available'
            WHERE state = 'booked'
              AND NOT EXISTS (SELECT 1 FROM booking b
                              WHERE b.inventoryid = inventory.id
                                AND b.bookingend > CURRENT_TIMESTAMP)
            """, nativeQuery = true)
    int releaseOrphanBooked();
}
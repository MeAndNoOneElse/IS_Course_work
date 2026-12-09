package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.inventory.domain.InStockId;

import java.util.Collection;
import java.util.List;

public interface InStockRepository extends JpaRepository<InStock, InStockId> {

    List<InStock> findAllByIdInventoryIdIn(Collection<Long> ids);

    boolean existsByIdSpotIdAndIdInventoryId(long spotId, long inventoryId);

    long countByIdInventoryId(long inventoryId);

    void deleteByIdSpotIdAndIdInventoryId(long spotId, long inventoryId);

    boolean existsByIdSpotId(long spotId);
}
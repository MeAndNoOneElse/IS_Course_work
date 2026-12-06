package ru.itmo.is.inventory.repository;

import org.springframework.data.jpa.repository.JpaRepository;
import ru.itmo.is.inventory.domain.Pricing;
import ru.itmo.is.inventory.domain.PricingId;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface PricingRepository extends JpaRepository<Pricing, PricingId> {

    List<Pricing> findAllByIdInventoryIdIn(Collection<Long> ids);

    Optional<Pricing> findByIdInventoryIdAndIdSpotId(long inventoryId, long spotId);

    boolean existsByIdSpotId(long spotId);
}
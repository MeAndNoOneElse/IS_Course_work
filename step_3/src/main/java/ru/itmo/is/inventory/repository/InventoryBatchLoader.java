package ru.itmo.is.inventory.repository;

import org.springframework.stereotype.Component;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.inventory.domain.InStock;
import ru.itmo.is.inventory.domain.Pricing;

import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Пакетная подгрузка размещений (PLAYBOOK §5.7, M-06R): ровно 3 запроса на страницу,
 * независимо от {@code size}. При нескольких {@code InStock} выбирается минимальный {@code spotId}.
 */
@Component
public class InventoryBatchLoader {

    private final InStockRepository inStockRepository;
    private final PricingRepository pricingRepository;
    private final RentalSpotRepository rentalSpotRepository;

    public InventoryBatchLoader(InStockRepository inStockRepository,
                                PricingRepository pricingRepository,
                                RentalSpotRepository rentalSpotRepository) {
        this.inStockRepository = inStockRepository;
        this.pricingRepository = pricingRepository;
        this.rentalSpotRepository = rentalSpotRepository;
    }

    public Map<Long, PlacementRow> loadPlacements(Collection<Long> inventoryIds) {
        if (inventoryIds == null || inventoryIds.isEmpty()) {
            return Map.of();
        }

        List<InStock> inStocks = inStockRepository.findAllByIdInventoryIdIn(inventoryIds);
        Map<Long, Long> spotByInventory = new HashMap<>();
        for (InStock inStock : inStocks) {
            Long inventoryId = inStock.getId().getInventoryId();
            Long spotId = inStock.getId().getSpotId();
            if (inventoryId == null || spotId == null) {
                continue;
            }
            spotByInventory.merge(inventoryId, spotId, Math::min);
        }
        if (spotByInventory.isEmpty()) {
            return Map.of();
        }

        Set<Long> spotIds = new LinkedHashSet<>(spotByInventory.values());
        List<RentalSpot> spots = rentalSpotRepository.findAllByIdIn(spotIds);
        Map<Long, String> addressBySpot = new HashMap<>();
        for (RentalSpot spot : spots) {
            addressBySpot.put(spot.getId(), spot.getAddress());
        }

        List<Pricing> pricings = pricingRepository.findAllByIdInventoryIdIn(spotByInventory.keySet());
        Map<String, Float> priceByInventoryAndSpot = new HashMap<>();
        for (Pricing pricing : pricings) {
            if (pricing.getId() != null) {
                priceByInventoryAndSpot.put(
                        key(pricing.getId().getInventoryId(), pricing.getId().getSpotId()),
                        pricing.getPrice());
            }
        }

        Map<Long, PlacementRow> result = new LinkedHashMap<>();
        spotByInventory.forEach((inventoryId, spotId) -> result.put(inventoryId, new PlacementRow(
                inventoryId,
                spotId,
                addressBySpot.get(spotId),
                priceByInventoryAndSpot.get(key(inventoryId, spotId)))));
        return result;
    }

    private static String key(Long inventoryId, Long spotId) {
        return inventoryId + ":" + spotId;
    }
}
package ru.itmo.is.catalog.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.web.dto.InventoryTypeResponse;
import ru.itmo.is.catalog.web.dto.SpotResponse;

/** Маппер справочников (FR-CAT-1/2/6). */
@Component
public class CatalogMapper {

    public SpotResponse toSpot(RentalSpot spot) {
        return new SpotResponse(spot.getId(), spot.getAddress());
    }

    public InventoryTypeResponse toInventoryType(InventoryType type) {
        Integer durabilityDays = type.getDurability() == null
                ? null
                : (int) type.getDurability().toDays();
        return new InventoryTypeResponse(type.getId(), type.getName(), durabilityDays);
    }
}
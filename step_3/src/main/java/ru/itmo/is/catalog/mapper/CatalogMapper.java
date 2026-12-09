package ru.itmo.is.catalog.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.domain.RentalSpot;
import ru.itmo.is.catalog.domain.RepairCenter;
import ru.itmo.is.catalog.web.dto.InventoryTypeResponse;
import ru.itmo.is.catalog.web.dto.RepairCenterResponse;
import ru.itmo.is.catalog.web.dto.SpotResponse;

/** Mapping for catalog read/write endpoints (FR-CAT-1/2/3/4/5/6/7/8/9/10). */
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

    public RepairCenterResponse toRepairCenter(RepairCenter repairCenter) {
        return new RepairCenterResponse(repairCenter.getId(), repairCenter.getAddress());
    }
}
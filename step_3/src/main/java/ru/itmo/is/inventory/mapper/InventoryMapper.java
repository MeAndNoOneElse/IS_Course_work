package ru.itmo.is.inventory.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.api.InventoryStateApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.repository.PlacementRow;
import ru.itmo.is.inventory.web.dto.InventoryItemResponse;

import java.math.BigDecimal;
import java.math.RoundingMode;

/** Маппер инвентаря (PLAYBOOK §8.4, OQ-15, D-26). */
@Component
public class InventoryMapper {

    public InventoryItemResponse toResponse(Inventory inventory, String typeName, PlacementRow placement) {
        InventoryConditionApi condition = inventory.getCondition() == null
                ? InventoryConditionApi.GOOD
                : EnumBridge.toApi(inventory.getCondition(), InventoryConditionApi.class);
        BigDecimal price = placement == null || placement.price() == null
                ? null
                : BigDecimal.valueOf(placement.price()).setScale(2, RoundingMode.HALF_UP);

        return new InventoryItemResponse(
                inventory.getId(),
                inventory.getTypeId(),
                typeName,
                inventory.getSize(),
                EnumBridge.toApi(inventory.getState(), InventoryStateApi.class),
                condition,
                inventory.getBookingPercent(),
                placement == null ? null : placement.spotId(),
                placement == null ? null : placement.spotAddress(),
                price);
    }
}
package ru.itmo.is.availability.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.availability.web.dto.AvailabilityItemResponse;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;
import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.persistence.PlpgsqlGateway;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Map;

/** Маппер доступности (FR-AVL-1/2, PLAYBOOK §8.4). */
@Component
public class AvailabilityMapper {

    public AvailabilityItemResponse toAvailabilityItem(PlpgsqlGateway.AvailableInventoryRow row) {
        BigDecimal price = row.spotPrice() == null
                ? null
                : BigDecimal.valueOf(row.spotPrice()).setScale(2, RoundingMode.HALF_UP);
        return new AvailabilityItemResponse(
                row.inventoryId(),
                EnumBridge.toApi(row.condition(), InventoryConditionApi.class),
                row.bookingPercent(),
                price,
                null,
                null);
    }

    /**
     * Stage-4 fixes #13: обогащение строки доступности именем типа и размером
     * предмета (контекст уже загружен вызывающей стороной — сервисом).
     */
    public AvailabilityItemResponse toAvailabilityItem(PlpgsqlGateway.AvailableInventoryRow row,
                                                       Map<Long, String> typeNames,
                                                       Map<Long, Float> sizes) {
        BigDecimal price = row.spotPrice() == null
                ? null
                : BigDecimal.valueOf(row.spotPrice()).setScale(2, RoundingMode.HALF_UP);
        return new AvailabilityItemResponse(
                row.inventoryId(),
                EnumBridge.toApi(row.condition(), InventoryConditionApi.class),
                row.bookingPercent(),
                price,
                typeNames.get(row.inventoryId()),
                sizes.get(row.inventoryId()));
    }

    public List<String> typeNameValues(Map<Long, String> typeNames) {
        return List.copyOf(typeNames.values());
    }

    public StockSummaryItemResponse toStockSummary(PlpgsqlGateway.StockSummaryRow row) {
        return new StockSummaryItemResponse(
                row.spotId(),
                row.spotAddress(),
                row.typeId(),
                row.typeName(),
                row.size(),
                row.availableCount());
    }
}

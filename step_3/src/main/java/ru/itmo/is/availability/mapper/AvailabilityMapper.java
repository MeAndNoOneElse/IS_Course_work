package ru.itmo.is.availability.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.availability.web.dto.AvailabilityItemResponse;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;
import ru.itmo.is.common.api.InventoryConditionApi;
import ru.itmo.is.common.db.EnumBridge;
import ru.itmo.is.common.persistence.PlpgsqlGateway;

import java.math.BigDecimal;
import java.math.RoundingMode;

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
                price);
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
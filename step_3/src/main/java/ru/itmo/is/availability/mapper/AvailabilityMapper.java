package ru.itmo.is.availability.mapper;

import org.springframework.stereotype.Component;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;
import ru.itmo.is.common.persistence.PlpgsqlGateway;

/** Маппер доступности (FR-AVL-2). */
@Component
public class AvailabilityMapper {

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
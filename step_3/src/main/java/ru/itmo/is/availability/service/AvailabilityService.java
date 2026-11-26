package ru.itmo.is.availability.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.availability.mapper.AvailabilityMapper;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;
import ru.itmo.is.common.persistence.PlpgsqlGateway;

import java.util.List;

/** Доступность и остатки (в M1 реализован только FR-AVL-2, требуемый SeedFixtureIT). */
@Service
public class AvailabilityService {

    private final PlpgsqlGateway plpgsqlGateway;
    private final AvailabilityMapper availabilityMapper;

    public AvailabilityService(PlpgsqlGateway plpgsqlGateway, AvailabilityMapper availabilityMapper) {
        this.plpgsqlGateway = plpgsqlGateway;
        this.availabilityMapper = availabilityMapper;
    }

    @Transactional(readOnly = true)
    public List<StockSummaryItemResponse> stockSummary(Long spotId) {
        return plpgsqlGateway.getAvailableStockSummary(spotId).stream()
                .map(availabilityMapper::toStockSummary)
                .toList();
    }
}
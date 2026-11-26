package ru.itmo.is.availability.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.availability.mapper.AvailabilityMapper;
import ru.itmo.is.availability.web.dto.AvailabilityItemResponse;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.PlpgsqlGateway;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;

import java.time.LocalDateTime;
import java.util.List;

/** Доступность и остатки: FR-AVL-1, FR-AVL-2, FR-AVL-3 (PLAYBOOK §9/M3). */
@Service
public class AvailabilityService {

    private final PlpgsqlGateway plpgsqlGateway;
    private final AvailabilityMapper availabilityMapper;
    private final RentalSpotRepository rentalSpotRepository;
    private final InventoryRepository inventoryRepository;

    public AvailabilityService(PlpgsqlGateway plpgsqlGateway,
                               AvailabilityMapper availabilityMapper,
                               RentalSpotRepository rentalSpotRepository,
                               InventoryRepository inventoryRepository) {
        this.plpgsqlGateway = plpgsqlGateway;
        this.availabilityMapper = availabilityMapper;
        this.rentalSpotRepository = rentalSpotRepository;
        this.inventoryRepository = inventoryRepository;
    }

    /** FR-AVL-1: список свободных предметов; неизвестные spot/type/size дают пустой список. */
    @Transactional(readOnly = true)
    public List<AvailabilityItemResponse> findAvailable(long spotId, long typeId, float size,
                                                         LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный интервал",
                    List.of(new FieldErrorItem("end", "Время начала и окончания обязательны")));
        }
        if (!start.isBefore(end)) {
            throw new ApiException(ErrorCode.VALIDATION_ERROR, "Некорректный интервал",
                    List.of(new FieldErrorItem("end",
                            "Время окончания должно быть позже времени начала")));
        }
        return plpgsqlGateway.getAvailableInventory(spotId, typeId, size, start, end).stream()
                .map(availabilityMapper::toAvailabilityItem)
                .toList();
    }

    /** FR-AVL-3: размеры на точке по всем состояниям; неизвестная точка — 404 (OQ-5). */
    @Transactional(readOnly = true)
    public List<Float> spotSizes(long spotId, long typeId) {
        if (!rentalSpotRepository.existsById(spotId)) {
            throw new ApiException(ErrorCode.NOT_FOUND, "Точка проката не найдена");
        }
        return inventoryRepository.findDistinctSizes(spotId, typeId);
    }

    /** FR-AVL-2: остатки из функции; строки не дозаполняются. */
    @Transactional(readOnly = true)
    public List<StockSummaryItemResponse> stockSummary(Long spotId) {
        return plpgsqlGateway.getAvailableStockSummary(spotId).stream()
                .map(availabilityMapper::toStockSummary)
                .toList();
    }
}
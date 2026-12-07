package ru.itmo.is.availability.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.availability.mapper.AvailabilityMapper;
import ru.itmo.is.availability.web.dto.AvailabilityItemResponse;
import ru.itmo.is.availability.web.dto.StockSummaryItemResponse;
import ru.itmo.is.catalog.domain.InventoryType;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.PlpgsqlGateway;
import ru.itmo.is.inventory.domain.Inventory;
import ru.itmo.is.inventory.repository.InventoryRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Доступность и остатки: FR-AVL-1, FR-AVL-2, FR-AVL-3 (PLAYBOOK §9/M3). */
@Service
public class AvailabilityService {

    private final PlpgsqlGateway plpgsqlGateway;
    private final AvailabilityMapper availabilityMapper;
    private final RentalSpotRepository rentalSpotRepository;
    private final InventoryRepository inventoryRepository;
    private final InventoryTypeRepository inventoryTypeRepository;

    public AvailabilityService(PlpgsqlGateway plpgsqlGateway,
                               AvailabilityMapper availabilityMapper,
                               RentalSpotRepository rentalSpotRepository,
                               InventoryRepository inventoryRepository,
                               InventoryTypeRepository inventoryTypeRepository) {
        this.plpgsqlGateway = plpgsqlGateway;
        this.availabilityMapper = availabilityMapper;
        this.rentalSpotRepository = rentalSpotRepository;
        this.inventoryRepository = inventoryRepository;
        this.inventoryTypeRepository = inventoryTypeRepository;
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
        List<PlpgsqlGateway.AvailableInventoryRow> rows =
                plpgsqlGateway.getAvailableInventory(spotId, typeId, size, start, end);
        return enrich(rows);
    }

    /**
     * Stage-4 fixes #13: обогащение свободных предметов именем типа и размером.
     * Вызов pl/pgsql `get_available_inventory` сохранён; enriched данными
     * поставляет JPA-контекст (Inventory + InventoryType) — это не замена функции.
     */
    private List<AvailabilityItemResponse> enrich(List<PlpgsqlGateway.AvailableInventoryRow> rows) {
        if (rows.isEmpty()) {
            return List.of();
        }
        Set<Long> inventoryIds = rows.stream()
                .map(PlpgsqlGateway.AvailableInventoryRow::inventoryId)
                .collect(Collectors.toSet());
        Map<Long, Inventory> inventories = inventoryRepository.findAllByIdIn(inventoryIds).stream()
                .collect(Collectors.toMap(Inventory::getId, inventory -> inventory));

        Set<Long> typeIds = inventories.values().stream()
                .map(Inventory::getTypeId)
                .collect(Collectors.toSet());
        Map<Long, String> typeNames = inventoryTypeRepository.findAllByIdIn(typeIds).stream()
                .collect(Collectors.toMap(InventoryType::getId, InventoryType::getName,
                        (first, second) -> first, HashMap::new));

        Map<Long, Float> sizes = new HashMap<>();
        for (Map.Entry<Long, Inventory> entry : inventories.entrySet()) {
            sizes.put(entry.getKey(), entry.getValue().getSize());
        }

        // Ключ маппера — inventoryId; передаю проекции inventoryId → (typeName, size).
        Map<Long, String> typeNameByInventory = new HashMap<>();
        for (Map.Entry<Long, Inventory> entry : inventories.entrySet()) {
            typeNameByInventory.put(entry.getKey(), typeNames.get(entry.getValue().getTypeId()));
        }

        return rows.stream()
                .map(row -> availabilityMapper.toAvailabilityItem(row, typeNameByInventory, sizes))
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

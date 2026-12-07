package ru.itmo.is.inventory.service;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import ru.itmo.is.catalog.repository.InventoryTypeRepository;
import ru.itmo.is.catalog.repository.RentalSpotRepository;
import ru.itmo.is.common.error.ApiException;
import ru.itmo.is.common.error.ErrorCode;
import ru.itmo.is.common.error.FieldErrorItem;
import ru.itmo.is.common.persistence.PlpgsqlGateway;
import ru.itmo.is.inventory.web.dto.PurchaseItemRequest;
import ru.itmo.is.inventory.web.dto.PurchaseRequest;
import ru.itmo.is.inventory.web.dto.PurchaseResponse;
import ru.itmo.is.inventory.web.dto.PurchaseResultResponse;

import java.util.ArrayList;
import java.util.List;

/** FR-INV-3: закупка через register_inventory_purchase (PLAYBOOK §9/M4, §5.6). */
@Service
public class PurchaseService {

    private final InventoryTypeRepository inventoryTypeRepository;
    private final RentalSpotRepository rentalSpotRepository;
    private final PlpgsqlGateway plpgsqlGateway;

    public PurchaseService(InventoryTypeRepository inventoryTypeRepository,
                           RentalSpotRepository rentalSpotRepository,
                           PlpgsqlGateway plpgsqlGateway) {
        this.inventoryTypeRepository = inventoryTypeRepository;
        this.rentalSpotRepository = rentalSpotRepository;
        this.plpgsqlGateway = plpgsqlGateway;
    }

    @Transactional
    public PurchaseResponse purchase(PurchaseRequest request) {
        List<PurchaseItemRequest> items = request.items();

        // Все проверки — до первого вызова процедуры (AC-CROSS-6).
        for (int i = 0; i < items.size(); i++) {
            PurchaseItemRequest item = items.get(i);
            String prefix = "items[" + i + "].";

            if (item.typeId() == null) {
                throw validationError(prefix + "typeId", "Тип инвентаря обязателен");
            }
            if (item.size() == null || item.size() <= 0f) {
                throw validationError(prefix + "size", "Размер должен быть больше 0");
            }
            if (item.bookingPercent() == null || item.bookingPercent() < 0f
                    || item.bookingPercent() > 100f) {
                throw validationError(prefix + "bookingPercent",
                        "Процент бронирования должен быть от 0 до 100");
            }
            if (item.purchasePrice() == null || item.purchasePrice() < 0f) {
                throw validationError(prefix + "purchasePrice", "Цена закупки не может быть отрицательной");
            }
            if (item.source() == null || item.source().isBlank()) {
                throw validationError(prefix + "source", "Источник закупки обязателен");
            }
            if (item.rentalPrice() != null && item.rentalPrice() < 0f) {
                throw validationError(prefix + "rentalPrice", "Тариф не может быть отрицательным");
            }
            if (item.rentalPrice() != null && item.spotId() == null) {
                throw validationError(prefix + "rentalPrice",
                        "Тариф можно задать только вместе с точкой проката");
            }
            // fixes round-3 #13: количество единиц закупки; null = 1.
            if (item.quantity() != null && item.quantity() < 1) {
                throw validationError(prefix + "quantity", "Количество должно быть не меньше 1");
            }
            if (item.quantity() != null && item.quantity() > 100) {
                throw validationError(prefix + "quantity", "Количество не должно превышать 100");
            }
            if (!inventoryTypeRepository.existsById(item.typeId())) {
                throw validationError(prefix + "typeId", "Тип инвентаря не найден");
            }
            if (item.spotId() != null && !rentalSpotRepository.existsById(item.spotId())) {
                throw validationError(prefix + "spotId", "Точка проката не найдена");
            }
        }

        List<PurchaseResultResponse> results = new ArrayList<>(items.size());
        for (PurchaseItemRequest item : items) {
            int quantity = item.quantity() == null ? 1 : item.quantity();
            for (int unit = 0; unit < quantity; unit++) {
                PlpgsqlGateway.PurchaseIds ids = plpgsqlGateway.registerInventoryPurchase(
                        item.typeId(),
                        item.size(),
                        item.bookingPercent(),
                        item.purchasePrice(),
                        item.source(),
                        item.spotId(),
                        item.rentalPrice());
                results.add(new PurchaseResultResponse(ids.inventoryId(), ids.purchaseId()));
            }
        }
        return new PurchaseResponse(results);
    }

    private static ApiException validationError(String field, String message) {
        return new ApiException(ErrorCode.VALIDATION_ERROR, "Тело запроса невалидно",
                List.of(new FieldErrorItem(field, message)));
    }
}